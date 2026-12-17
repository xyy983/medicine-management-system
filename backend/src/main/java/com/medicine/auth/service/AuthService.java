package com.medicine.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medicine.auth.dto.LoginRequest;
import com.medicine.auth.dto.PasswordChangeRequest;
import com.medicine.auth.entity.SysUser;
import com.medicine.auth.mapper.SysUserMapper;
import com.medicine.common.BusinessException;
import com.medicine.util.JwtUtil;
import com.medicine.util.PasswordUtil;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务层：公共认证与在职账号查询
 */
@Service
public class AuthService {

    private final SysUserMapper userMapper;
    private final JwtUtil jwtUtil;

    public AuthService(SysUserMapper userMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
    }

    public List<Map<String, Object>> listActiveAccounts() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId));
        Map<String, Integer> roleOrder = Map.of("ADMIN", 1, "PHARMACIST", 2, "CASHIER", 3);
        users.sort(Comparator.comparingInt((SysUser u) -> roleOrder.getOrDefault(u.getRole(), 9))
                .thenComparingLong(SysUser::getId));

        return users.stream().map(u -> {
            Map<String, Object> item = new HashMap<>();
            item.put("username", u.getUsername());
            item.put("realName", u.getRealName());
            item.put("role", u.getRole());
            return item;
        }).toList();
    }

    public Map<String, Object> login(LoginRequest req) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername()));
        if (user == null || !user.getPassword().equals(PasswordUtil.sha256(req.getPassword()))) {
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("该账号已被禁用或已离职，请联系店长/管理员");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", sanitizeUser(user));
        return data;
    }

    public Map<String, Object> getUserInfo(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(401, "用户不存在");
        }
        return sanitizeUser(user);
    }

    public void changePassword(Long userId, PasswordChangeRequest req) {
        SysUser user = userMapper.selectById(userId);
        if (user == null || !user.getPassword().equals(PasswordUtil.sha256(req.getOldPassword()))) {
            throw new BusinessException("原密码输入错误");
        }
        if (req.getOldPassword().equals(req.getNewPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }
        user.setPassword(PasswordUtil.sha256(req.getNewPassword()));
        userMapper.updateById(user);
    }

    private Map<String, Object> sanitizeUser(SysUser u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("realName", u.getRealName());
        m.put("role", u.getRole());
        m.put("phone", u.getPhone());
        return m;
    }
}
