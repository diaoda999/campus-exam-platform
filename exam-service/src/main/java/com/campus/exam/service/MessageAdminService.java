package com.campus.exam.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.exam.common.enums.LocalMessageStatusEnum;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.PageResult;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.mapper.LocalMessageMapper;
import com.campus.exam.model.entity.LocalMessage;
import com.campus.exam.service.support.ReliableMessageSender;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 本地消息表运维：分页查看、人工重投、人工置为 DEAD。
 */
@Service
@RequiredArgsConstructor
public class MessageAdminService {

    private final LocalMessageMapper messageMapper;
    private final ReliableMessageSender messageSender;

    public PageResult<LocalMessage> page(long pageNum, long pageSize, String status) {
        Page<LocalMessage> page = messageMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<LocalMessage>lambdaQuery()
                        .eq(status != null && !status.isBlank(), LocalMessage::getStatus, status)
                        .orderByDesc(LocalMessage::getId));
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    public void replay(Long id) {
        LocalMessage message = messageMapper.selectById(id);
        if (message == null) {
            throw new BizException(ResultCode.NOT_FOUND, "消息不存在");
        }
        LocalMessage update = new LocalMessage();
        update.setId(id);
        update.setStatus(LocalMessageStatusEnum.PENDING.getCode());
        update.setRetryCount(0);
        update.setNextRetryTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());
        messageMapper.updateById(update);
        message.setStatus(LocalMessageStatusEnum.PENDING.getCode());
        messageSender.doSend(message);
    }

    public void markDead(Long id) {
        LocalMessage message = messageMapper.selectById(id);
        if (message == null) {
            throw new BizException(ResultCode.NOT_FOUND, "消息不存在");
        }
        messageSender.markDead(id);
    }
}
