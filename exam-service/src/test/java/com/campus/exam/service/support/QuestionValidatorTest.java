package com.campus.exam.service.support;

import com.campus.exam.common.exception.BizException;
import com.campus.exam.model.dto.QuestionDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuestionValidatorTest {

    private QuestionDTO build(Integer type, String options, String answer) {
        QuestionDTO dto = new QuestionDTO();
        dto.setType(type);
        dto.setStem("测试题干");
        dto.setOptions(options);
        dto.setAnswer(answer);
        dto.setDifficulty(1);
        return dto;
    }

    @Test
    @DisplayName("单选题答案属于选项时通过")
    void singleValid() {
        String options = "[{\"key\":\"A\",\"text\":\"甲\"},{\"key\":\"B\",\"text\":\"乙\"}]";
        assertDoesNotThrow(() -> QuestionValidator.validate(build(1, options, "B")));
    }

    @Test
    @DisplayName("单选题答案不在选项内时拒绝")
    void singleInvalidAnswer() {
        String options = "[{\"key\":\"A\",\"text\":\"甲\"},{\"key\":\"B\",\"text\":\"乙\"}]";
        assertThrows(BizException.class, () -> QuestionValidator.validate(build(1, options, "C")));
    }

    @Test
    @DisplayName("多选题答案重复时拒绝")
    void multipleDuplicate() {
        String options = "[{\"key\":\"A\",\"text\":\"甲\"},{\"key\":\"B\",\"text\":\"乙\"}]";
        assertThrows(BizException.class, () -> QuestionValidator.validate(build(2, options, "AAB")));
    }

    @Test
    @DisplayName("判断题答案必须是 TRUE 或 FALSE")
    void judgeInvalid() {
        assertThrows(BizException.class, () -> QuestionValidator.validate(build(3, null, "YES")));
        assertDoesNotThrow(() -> QuestionValidator.validate(build(3, null, "TRUE")));
    }

    @Test
    @DisplayName("未知题型直接拒绝")
    void unknownType() {
        assertThrows(BizException.class, () -> QuestionValidator.validate(build(99, null, "A")));
    }
}
