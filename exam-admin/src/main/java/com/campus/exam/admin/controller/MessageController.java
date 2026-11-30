package com.campus.exam.admin.controller;

import com.campus.exam.admin.security.RequireRole;
import com.campus.exam.common.result.PageResult;
import com.campus.exam.common.result.Result;
import com.campus.exam.model.entity.LocalMessage;
import com.campus.exam.service.MessageAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "本地消息运维")
@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
@RequireRole("ADMIN")
public class MessageController {

    private final MessageAdminService messageAdminService;

    @Operation(summary = "本地消息分页")
    @GetMapping("/page")
    public Result<PageResult<LocalMessage>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                 @RequestParam(defaultValue = "10") long pageSize,
                                                 @RequestParam(required = false) String status) {
        return Result.ok(messageAdminService.page(pageNum, pageSize, status));
    }

    @Operation(summary = "人工重投")
    @PostMapping("/replay")
    public Result<Void> replay(@RequestParam Long id) {
        messageAdminService.replay(id);
        return Result.ok();
    }

    @Operation(summary = "人工标记 DEAD")
    @PostMapping("/dead")
    public Result<Void> dead(@RequestParam Long id) {
        messageAdminService.markDead(id);
        return Result.ok();
    }
}
