package com.campus.exam.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.exam.common.constant.RedisKeys;
import com.campus.exam.common.context.LoginUser;
import com.campus.exam.common.context.UserContext;
import com.campus.exam.common.enums.ExamRecordStatusEnum;
import com.campus.exam.common.enums.ExamStatusEnum;
import com.campus.exam.common.enums.RoleEnum;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.mapper.ExamAnswerMapper;
import com.campus.exam.mapper.ExamMapper;
import com.campus.exam.mapper.ExamRecordMapper;
import com.campus.exam.mapper.PaperMapper;
import com.campus.exam.mapper.ScoreStatMapper;
import com.campus.exam.mapper.SysClassMapper;
import com.campus.exam.mapper.SysUserMapper;
import com.campus.exam.model.entity.Exam;
import com.campus.exam.model.entity.ExamRecord;
import com.campus.exam.model.entity.Paper;
import com.campus.exam.model.entity.ScoreStat;
import com.campus.exam.model.entity.SysClass;
import com.campus.exam.model.entity.SysUser;
import com.campus.exam.model.mq.ExamMqMessage;
import com.campus.exam.model.vo.ClassStatVO;
import com.campus.exam.service.support.ReliableMessageSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 班级成绩统计：Cache-Aside，Redis 未命中时先读 score_stat 快照，再回退实时计算。
 * 成绩发布/变更时主动删缓存，统计计算也可由 MQ 异步触发。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatService {

    private final ExamMapper examMapper;
    private final ExamRecordMapper recordMapper;
    private final ExamAnswerMapper answerMapper;
    private final PaperMapper paperMapper;
    private final ScoreStatMapper scoreStatMapper;
    private final SysClassMapper classMapper;
    private final SysUserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final ReliableMessageSender messageSender;
    private final StatSnapshotWriter snapshotWriter;

    @Value("${exam.stat.pass-rate:0.6}")
    private double passRate;

    @Value("${exam.stat.segment-rates:0.6,0.7,0.8,0.9}")
    private String segmentRatesConfig;

    public ClassStatVO getStat(Long examId) {
        Exam exam = mustExam(examId);
        if (!ExamStatusEnum.PUBLISHED.getCode().equals(exam.getStatus())) {
            throw new BizException("成绩尚未发布，暂不能查看统计");
        }
        checkTeacherPermission(exam);
        String key = RedisKeys.classStat(exam.getClassId(), examId);
        String cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            ClassStatVO vo = JSONUtil.toBean(cached, ClassStatVO.class);
            vo.setFromCache(true);
            return vo;
        }
        ScoreStat snapshot = scoreStatMapper.selectOne(Wrappers.<ScoreStat>lambdaQuery()
                .eq(ScoreStat::getExamId, examId).last("LIMIT 1"));
        ClassStatVO vo;
        if (snapshot != null && snapshot.getStatJson() != null) {
            vo = JSONUtil.toBean(snapshot.getStatJson(), ClassStatVO.class);
            vo.setFromCache(true);
        } else {
            vo = compute(examId);
        }
        redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(vo),
                RedisKeys.STAT_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    public ClassStatVO compute(Long examId) {
        Exam exam = mustExam(examId);
        Paper paper = paperMapper.selectById(exam.getPaperId());
        if (paper == null || paper.getTotalScore() == null || paper.getTotalScore() <= 0) {
            throw new BizException(ResultCode.NOT_FOUND, "试卷不存在或总分异常");
        }
        List<ExamRecord> records = recordMapper.selectByExamAndStatus(examId, List.of(
                ExamRecordStatusEnum.GRADED.getCode(),
                ExamRecordStatusEnum.PUBLISHED.getCode()));

        ClassStatVO vo = new ClassStatVO();
        vo.setExamId(examId);
        vo.setClassId(exam.getClassId());
        vo.setExamName(exam.getExamName());
        vo.setAttendCount(records.size());
        int totalStudents = Math.toIntExact(userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getClassId, exam.getClassId())
                .eq(SysUser::getRole, RoleEnum.STUDENT.getCode())
                .eq(SysUser::getStatus, 1)));
        vo.setTotalStudents(totalStudents);
        vo.setAbsentCount(Math.max(0, totalStudents - records.size()));
        vo.setFromCache(false);

        if (records.isEmpty()) {
            vo.setAvgScore(BigDecimal.ZERO);
            vo.setMaxScore(BigDecimal.ZERO);
            vo.setMinScore(BigDecimal.ZERO);
            vo.setPassRate(BigDecimal.ZERO);
            vo.setScoreSegments(Arrays.asList(0, 0, 0, 0, 0));
            vo.setQuestionCorrectRate(Map.of());
            snapshotWriter.save(exam, vo);
            return vo;
        }

        BigDecimal sum = BigDecimal.ZERO, max = BigDecimal.ZERO,
                min = BigDecimal.valueOf(Double.MAX_VALUE), passLine;
        int[] seg = new int[5];
        int pass = 0;
        double[] rates = segmentRates();
        BigDecimal full = BigDecimal.valueOf(paper.getTotalScore());
        passLine = full.multiply(BigDecimal.valueOf(passRate));
        for (ExamRecord r : records) {
            BigDecimal s = r.getTotalScore() == null ? BigDecimal.ZERO : r.getTotalScore();
            sum = sum.add(s);
            max = max.max(s);
            min = min.min(s);
            if (s.compareTo(passLine) >= 0) {
                pass++;
            }
            double ratio = s.doubleValue() / full.doubleValue();
            int idx = 0;
            while (idx < rates.length && ratio >= rates[idx]) {
                idx++;
            }
            seg[Math.min(idx, seg.length - 1)]++;
        }
        int n = records.size();
        vo.setAvgScore(sum.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP));
        vo.setMaxScore(max);
        vo.setMinScore(min.compareTo(BigDecimal.valueOf(Double.MAX_VALUE)) == 0 ? BigDecimal.ZERO : min);
        vo.setPassRate(BigDecimal.valueOf(pass).divide(BigDecimal.valueOf(n), 4, RoundingMode.HALF_UP));
        vo.setScoreSegments(Arrays.asList(seg[0], seg[1], seg[2], seg[3], seg[4]));

        Map<Long, BigDecimal> rateMap = new HashMap<>();
        for (Map<String, Object> row : answerMapper.selectQuestionRates(examId)) {
            Long qid = ((Number) row.get("questionId")).longValue();
            BigDecimal rate = row.get("rate") == null ? BigDecimal.ZERO
                    : BigDecimal.valueOf(((Number) row.get("rate")).doubleValue())
                    .setScale(4, RoundingMode.HALF_UP);
            rateMap.put(qid, rate);
        }
        vo.setQuestionCorrectRate(rateMap);
        snapshotWriter.save(exam, vo);
        return vo;
    }

    /** MQ 消费者：异步重算并刷新缓存 */
    public void consumeStat(String payload) {
        ExamMqMessage msg = JSONUtil.toBean(payload, ExamMqMessage.class);
        ClassStatVO vo = compute(msg.getExamId());
        Exam exam = mustExam(msg.getExamId());
        redisTemplate.opsForValue().set(RedisKeys.classStat(exam.getClassId(), msg.getExamId()),
                JSONUtil.toJsonStr(vo), RedisKeys.STAT_TTL_MINUTES, TimeUnit.MINUTES);
        messageSender.markConsumed(msg.getMsgKey());
        log.info("班级统计异步计算完成 examId={}", msg.getExamId());
    }

    private double[] segmentRates() {
        String[] parts = segmentRatesConfig.split(",");
        double[] rates = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            rates[i] = Double.parseDouble(parts[i].trim());
        }
        return rates;
    }

    private void checkTeacherPermission(Exam exam) {
        LoginUser user = UserContext.get();
        if (user == null || RoleEnum.ADMIN.getCode().equals(user.getRole())) {
            return;
        }
        SysClass clazz = exam.getClassId() == null ? null : classMapper.selectById(exam.getClassId());
        if (clazz != null && clazz.getTeacherId() != null
                && !user.getUserId().equals(clazz.getTeacherId())) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
    }

    private Exam mustExam(Long examId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试不存在");
        }
        return exam;
    }
}
