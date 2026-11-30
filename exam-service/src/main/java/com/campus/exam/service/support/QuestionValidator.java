package com.campus.exam.service.support;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.campus.exam.common.enums.QuestionTypeEnum;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.model.dto.QuestionDTO;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 题目结构校验：题型范围、选项与答案的对应关系、判断与填空的取值格式。
 * 纯函数，便于单元测试。
 */
public final class QuestionValidator {

    private QuestionValidator() {
    }

    public static void validate(QuestionDTO dto) {
        QuestionTypeEnum type = QuestionTypeEnum.of(dto.getType());
        switch (type) {
            case SINGLE -> {
                Set<String> keys = optionKeys(dto.getOptions());
                String answer = dto.getAnswer() == null ? "" : dto.getAnswer().trim();
                if (!keys.contains(answer)) {
                    throw new BizException("单选题答案必须属于选项");
                }
            }
            case MULTIPLE -> {
                Set<String> keys = optionKeys(dto.getOptions());
                String answer = dto.getAnswer() == null ? "" : dto.getAnswer().trim();
                if (answer.isEmpty()) {
                    throw new BizException("多选题答案不能为空");
                }
                List<String> parts = answer.chars().mapToObj(c -> String.valueOf((char) c)).toList();
                if (parts.size() != new HashSet<>(parts).size()) {
                    throw new BizException("多选题答案不能重复");
                }
                if (!keys.containsAll(parts)) {
                    throw new BizException("多选题答案必须属于选项");
                }
            }
            case JUDGE -> {
                String answer = dto.getAnswer() == null ? "" : dto.getAnswer().trim();
                if (!"TRUE".equalsIgnoreCase(answer) && !"FALSE".equalsIgnoreCase(answer)) {
                    throw new BizException("判断题答案必须为 TRUE 或 FALSE");
                }
            }
            case FILL -> {
                if (dto.getAnswer() == null || dto.getAnswer().isBlank()) {
                    throw new BizException("填空题答案不能为空");
                }
            }
            default -> {
            }
        }
    }

    private static Set<String> optionKeys(String options) {
        if (options == null || !JSONUtil.isTypeJSONArray(options)) {
            throw new BizException("选择题必须提供 JSON 格式的选项");
        }
        Set<String> keys = new HashSet<>();
        for (Object item : JSONUtil.parseArray(options)) {
            String key = ((JSONObject) item).getStr("key");
            if (key != null && !key.isBlank()) {
                keys.add(key);
            }
        }
        if (keys.isEmpty()) {
            throw new BizException("选择题必须设置选项");
        }
        return keys;
    }
}
