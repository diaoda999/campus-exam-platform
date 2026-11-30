package com.campus.exam.service;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.exam.common.enums.RoleEnum;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.PageResult;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.mapper.ExamRecordMapper;
import com.campus.exam.mapper.SysClassMapper;
import com.campus.exam.mapper.SysUserMapper;
import com.campus.exam.model.dto.UserDTO;
import com.campus.exam.model.entity.ExamRecord;
import com.campus.exam.model.entity.SysClass;
import com.campus.exam.model.entity.SysUser;
import com.campus.exam.model.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysUserService {

    private final SysUserMapper userMapper;
    private final SysClassMapper classMapper;
    private final ExamRecordMapper recordMapper;

    @Transactional
    public Long create(UserDTO dto) {
        Long count = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, dto.getUsername()));
        if (count > 0) {
            throw new BizException("用户名已存在");
        }
        String role = dto.getRole() == null ? RoleEnum.STUDENT.getCode() : dto.getRole();
        validateRole(role);
        String password = dto.getPassword() == null ? "123456" : dto.getPassword();
        validatePassword(password);
        validateClass(dto.getClassId(), role);
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(BCrypt.hashpw(password));
        user.setRealName(dto.getRealName());
        user.setRole(role);
        user.setClassId(dto.getClassId());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        userMapper.insert(user);
        return user.getId();
    }

    @Transactional
    public void update(UserDTO dto) {
        SysUser existed = userMapper.selectById(dto.getId());
        if (existed == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        String role = dto.getRole() == null ? existed.getRole() : dto.getRole();
        validateRole(role);
        Long classId = dto.getClassId() == null ? existed.getClassId() : dto.getClassId();
        validateClass(classId, role);
        SysUser user = new SysUser();
        user.setId(dto.getId());
        user.setRealName(dto.getRealName());
        user.setRole(role);
        user.setClassId(classId);
        user.setStatus(dto.getStatus());
        if (dto.getUsername() != null && !dto.getUsername().isBlank()
                && !dto.getUsername().equals(existed.getUsername())) {
            Long count = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getUsername, dto.getUsername())
                    .ne(SysUser::getId, dto.getId()));
            if (count > 0) {
                throw new BizException("用户名已存在");
            }
            user.setUsername(dto.getUsername());
        }
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            validatePassword(dto.getPassword());
            user.setPassword(BCrypt.hashpw(dto.getPassword()));
        }
        userMapper.updateById(user);
    }

    private void validateRole(String role) {
        boolean valid = Arrays.stream(RoleEnum.values()).anyMatch(r -> r.getCode().equals(role));
        if (!valid) {
            throw new BizException("角色不合法");
        }
    }

    private void validatePassword(String password) {
        if (password.length() < 6) {
            throw new BizException("密码长度不能少于6位");
        }
    }

    private void validateClass(Long classId, String role) {
        if (classId != null && classMapper.selectById(classId) == null) {
            throw new BizException("班级不存在");
        }
        if (RoleEnum.STUDENT.getCode().equals(role) && classId == null) {
            throw new BizException("学生必须选择班级");
        }
    }

    public PageResult<UserVO> page(long pageNum, long pageSize, String role, Long classId) {
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<SysUser>lambdaQuery()
                        .eq(role != null, SysUser::getRole, role)
                        .eq(classId != null, SysUser::getClassId, classId)
                        .orderByAsc(SysUser::getId));
        Map<Long, String> classNameMap = classMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysClass::getId, SysClass::getClassName));
        List<UserVO> list = page.getRecords().stream().map(u -> {
            UserVO vo = new UserVO();
            vo.setId(u.getId());
            vo.setUsername(u.getUsername());
            vo.setRealName(u.getRealName());
            vo.setRole(u.getRole());
            vo.setClassId(u.getClassId());
            vo.setClassName(u.getClassId() == null ? null : classNameMap.get(u.getClassId()));
            vo.setStatus(u.getStatus());
            return vo;
        }).toList();
        return PageResult.of(page.getTotal(), pageNum, pageSize, list);
    }

    public List<SysUser> listStudents(Long classId) {
        return userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, RoleEnum.STUDENT.getCode())
                .eq(classId != null, SysUser::getClassId, classId)
                .eq(SysUser::getStatus, 1));
    }

    @Transactional
    public void delete(Long id) {
        Long records = recordMapper.selectCount(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getUserId, id));
        if (records > 0) {
            throw new BizException("该用户存在考试记录，不能删除");
        }
        userMapper.deleteById(id);
    }
}
