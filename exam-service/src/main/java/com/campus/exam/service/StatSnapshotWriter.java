package com.campus.exam.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.exam.mapper.ScoreStatMapper;
import com.campus.exam.model.entity.Exam;
import com.campus.exam.model.entity.ScoreStat;
import com.campus.exam.model.vo.ClassStatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 统计快照写入：独立 Bean 承载事务，避免同类内部调用导致事务注解失效。
 */
@Service
@RequiredArgsConstructor
public class StatSnapshotWriter {

    private final ScoreStatMapper scoreStatMapper;

    @Transactional
    public void save(Exam exam, ClassStatVO vo) {
        ScoreStat exist = scoreStatMapper.selectOne(Wrappers.<ScoreStat>lambdaQuery()
                .eq(ScoreStat::getExamId, exam.getId()).last("LIMIT 1"));
        ScoreStat stat = exist == null ? new ScoreStat() : exist;
        stat.setExamId(exam.getId());
        stat.setClassId(exam.getClassId());
        stat.setStatJson(JSONUtil.toJsonStr(vo));
        stat.setVersion(exist == null ? 1 : (exist.getVersion() == null ? 1 : exist.getVersion() + 1));
        stat.setUpdateTime(LocalDateTime.now());
        if (exist == null) {
            stat.setCreateTime(LocalDateTime.now());
            scoreStatMapper.insert(stat);
        } else {
            scoreStatMapper.updateById(stat);
        }
    }
}
