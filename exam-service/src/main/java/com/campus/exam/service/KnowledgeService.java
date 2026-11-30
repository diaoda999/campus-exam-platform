package com.campus.exam.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.mapper.KnowledgePointMapper;
import com.campus.exam.mapper.QuestionKnowledgeMapper;
import com.campus.exam.model.dto.KnowledgeDTO;
import com.campus.exam.model.entity.KnowledgePoint;
import com.campus.exam.model.entity.QuestionKnowledge;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final KnowledgePointMapper knowledgeMapper;
    private final QuestionKnowledgeMapper qkMapper;

    public List<KnowledgePoint> tree() {
        List<KnowledgePoint> all = knowledgeMapper.selectList(Wrappers.<KnowledgePoint>lambdaQuery()
                .orderByAsc(KnowledgePoint::getId));
        Map<Long, KnowledgePoint> byId = new HashMap<>();
        all.forEach(k -> {
            k.setChildren(new ArrayList<>());
            byId.put(k.getId(), k);
        });
        List<KnowledgePoint> roots = new ArrayList<>();
        for (KnowledgePoint point : all) {
            KnowledgePoint parent = point.getParentId() == null ? null : byId.get(point.getParentId());
            if (parent == null) {
                roots.add(point);
            } else {
                parent.getChildren().add(point);
            }
        }
        return roots;
    }

    @Transactional
    public Long save(KnowledgeDTO dto) {
        if (dto.getParentId() != null && dto.getParentId() != 0L) {
            if (dto.getParentId().equals(dto.getId())) {
                throw new BizException("父节点不能指向自身");
            }
            if (knowledgeMapper.selectById(dto.getParentId()) == null) {
                throw new BizException(ResultCode.NOT_FOUND, "父节点不存在");
            }
        }
        KnowledgePoint point = new KnowledgePoint();
        point.setId(dto.getId());
        point.setName(dto.getName());
        point.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        if (dto.getId() == null) {
            knowledgeMapper.insert(point);
        } else {
            knowledgeMapper.updateById(point);
        }
        return point.getId();
    }

    @Transactional
    public void delete(Long id) {
        Long children = knowledgeMapper.selectCount(Wrappers.<KnowledgePoint>lambdaQuery()
                .eq(KnowledgePoint::getParentId, id));
        if (children > 0) {
            throw new BizException("该知识点存在子节点，不能删除");
        }
        Long refs = qkMapper.selectCount(Wrappers.<QuestionKnowledge>lambdaQuery()
                .eq(QuestionKnowledge::getKnowledgeId, id));
        if (refs > 0) {
            throw new BizException("该知识点已被题目引用，不能删除");
        }
        knowledgeMapper.deleteById(id);
    }
}
