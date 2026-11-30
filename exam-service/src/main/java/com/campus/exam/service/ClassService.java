package com.campus.exam.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.mapper.ExamMapper;
import com.campus.exam.mapper.SysClassMapper;
import com.campus.exam.mapper.SysUserMapper;
import com.campus.exam.model.dto.ClassDTO;
import com.campus.exam.model.entity.Exam;
import com.campus.exam.model.entity.SysClass;
import com.campus.exam.model.entity.SysUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ClassService {

    private final SysClassMapper classMapper;
    private final SysUserMapper userMapper;
    private final ExamMapper examMapper;

    public List<SysClass> list() {
        return classMapper.selectList(Wrappers.<SysClass>lambdaQuery().orderByAsc(SysClass::getId));
    }

    @Transactional
    public Long save(ClassDTO dto) {
        SysClass clazz = new SysClass();
        clazz.setId(dto.getId());
        clazz.setClassName(dto.getClassName());
        clazz.setTeacherId(dto.getTeacherId());
        if (dto.getId() == null) {
            classMapper.insert(clazz);
        } else {
            classMapper.updateById(clazz);
        }
        return clazz.getId();
    }

    @Transactional
    public void delete(Long id) {
        Long users = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getClassId, id));
        if (users > 0) {
            throw new BizException("班级下仍有用户，不能删除");
        }
        Long exams = examMapper.selectCount(Wrappers.<Exam>lambdaQuery().eq(Exam::getClassId, id));
        if (exams > 0) {
            throw new BizException("班级已绑定考试，不能删除");
        }
        classMapper.deleteById(id);
    }
}
