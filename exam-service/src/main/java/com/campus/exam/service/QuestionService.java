package com.campus.exam.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.exam.common.context.UserContext;
import com.campus.exam.common.enums.QuestionTypeEnum;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.PageResult;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.mapper.KnowledgePointMapper;
import com.campus.exam.mapper.PaperQuestionMapper;
import com.campus.exam.mapper.QuestionKnowledgeMapper;
import com.campus.exam.mapper.QuestionMapper;
import com.campus.exam.model.dto.QuestionDTO;
import com.campus.exam.model.dto.QuestionQuery;
import com.campus.exam.model.entity.KnowledgePoint;
import com.campus.exam.model.entity.PaperQuestion;
import com.campus.exam.model.entity.Question;
import com.campus.exam.model.entity.QuestionKnowledge;
import com.campus.exam.model.vo.QuestionVO;
import com.campus.exam.service.support.QuestionValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionService {

    private final QuestionMapper questionMapper;
    private final QuestionKnowledgeMapper qkMapper;
    private final KnowledgePointMapper knowledgeMapper;
    private final PaperQuestionMapper paperQuestionMapper;

    @Transactional
    public Long save(QuestionDTO dto) {
        QuestionValidator.validate(dto);
        Question question = new Question();
        question.setId(dto.getId());
        question.setType(dto.getType());
        question.setStem(dto.getStem());
        question.setOptions(dto.getOptions());
        question.setAnswer(dto.getAnswer());
        question.setAnalysis(dto.getAnalysis());
        question.setDifficulty(dto.getDifficulty());
        question.setCreatorId(UserContext.getUserId());
        if (dto.getId() == null) {
            question.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
            question.setUseCount(0);
            questionMapper.insert(question);
        } else {
            Question existed = questionMapper.selectById(dto.getId());
            if (existed == null) {
                throw new BizException(ResultCode.NOT_FOUND, "题目不存在");
            }
            question.setUseCount(existed.getUseCount());
            question.setStatus(dto.getStatus() == null ? existed.getStatus() : dto.getStatus());
            question.setCreatorId(existed.getCreatorId());
            questionMapper.updateById(question);
        }
        if (dto.getKnowledgeIds() != null) {
            qkMapper.delete(Wrappers.<QuestionKnowledge>lambdaQuery()
                    .eq(QuestionKnowledge::getQuestionId, question.getId()));
            for (Long kpId : dto.getKnowledgeIds()) {
                QuestionKnowledge qk = new QuestionKnowledge();
                qk.setQuestionId(question.getId());
                qk.setKnowledgeId(kpId);
                qkMapper.insert(qk);
            }
        }
        return question.getId();
    }

    public QuestionVO detail(Long id) {
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw new BizException(ResultCode.NOT_FOUND, "题目不存在");
        }
        QuestionVO vo = toVO(question, Collections.emptyMap());
        vo.setKnowledgeIds(qkMapper.selectKnowledgeIds(id));
        return vo;
    }

    public PageResult<QuestionVO> page(QuestionQuery query) {
        Page<Question> page = questionMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Question>lambdaQuery()
                        .eq(query.getType() != null, Question::getType, query.getType())
                        .eq(query.getDifficulty() != null, Question::getDifficulty, query.getDifficulty())
                        .eq(query.getStatus() != null, Question::getStatus, query.getStatus())
                        .like(query.getKeyword() != null && !query.getKeyword().isBlank(),
                                Question::getStem, query.getKeyword())
                        .inSql(query.getKnowledgeId() != null, Question::getId,
                                "SELECT question_id FROM question_knowledge WHERE knowledge_id = "
                                        + query.getKnowledgeId())
                        .orderByDesc(Question::getId));

        Map<Long, String> kpNameMap = knowledgeMapper.selectList(null).stream()
                .collect(Collectors.toMap(KnowledgePoint::getId, KnowledgePoint::getName));

        List<QuestionVO> records = page.getRecords().stream().map(q -> {
            QuestionVO vo = toVO(q, kpNameMap);
            List<Long> kpIds = qkMapper.selectKnowledgeIds(q.getId());
            vo.setKnowledgeIds(kpIds);
            vo.setKnowledgeNames(kpIds.stream().map(kpNameMap::get).filter(java.util.Objects::nonNull).toList());
            return vo;
        }).toList();
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), records);
    }

    @Transactional
    public void delete(Long id) {
        Long refs = paperQuestionMapper.selectCount(Wrappers.<PaperQuestion>lambdaQuery()
                .eq(PaperQuestion::getQuestionId, id));
        if (refs > 0) {
            throw new BizException("该题目已被试卷引用，不能删除");
        }
        questionMapper.deleteById(id);
        qkMapper.delete(Wrappers.<QuestionKnowledge>lambdaQuery().eq(QuestionKnowledge::getQuestionId, id));
    }

    private QuestionVO toVO(Question q, Map<Long, String> kpNameMap) {
        QuestionVO vo = new QuestionVO();
        vo.setId(q.getId());
        vo.setType(q.getType());
        vo.setTypeDesc(QuestionTypeEnum.of(q.getType()).getDesc());
        vo.setStem(q.getStem());
        vo.setOptions(q.getOptions());
        vo.setAnswer(q.getAnswer());
        vo.setAnalysis(q.getAnalysis());
        vo.setDifficulty(q.getDifficulty());
        vo.setUseCount(q.getUseCount());
        vo.setStatus(q.getStatus());
        vo.setCreateTime(q.getCreateTime());
        return vo;
    }
}
