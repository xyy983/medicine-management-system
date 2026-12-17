package com.medicine.modules.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medicine.auth.entity.SysUser;
import com.medicine.auth.mapper.SysUserMapper;
import com.medicine.common.BusinessException;
import com.medicine.util.PasswordUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 店长模块服务层：员工账号招录、离职状态管理、防自锁校验与在职团队统计
 */
@Service
public class AdminUserService {

    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "PHARMACIST", "CASHIER");

    private final SysUserMapper userMapper;

    public AdminUserService(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public List<SysUser> listUsers() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .orderByAsc(SysUser::getId));
        users.forEach(u -> u.setPassword(null));
        return users;
    }

    public void saveUser(Long currentUserId, SysUser user) {
        if (!StringUtils.hasText(user.getRealName())) {
            throw new BusinessException("真实姓名不能为空");
        }
        if (!StringUtils.hasText(user.getRole()) || !VALID_ROLES.contains(user.getRole())) {
            throw new BusinessException("岗位角色不合法，仅支持店长/药师/收银员");
        }
        if (user.getStatus() != null && user.getStatus() != 0 && user.getStatus() != 1) {
            throw new BusinessException("员工在职状态参数不合法");
        }

        if (user.getId() == null) {
            if (!StringUtils.hasText(user.getUsername())) {
                throw new BusinessException("登录账号不能为空");
            }
            String username = user.getUsername().trim();
            Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username));
            if (exists != null && exists > 0) {
                throw new BusinessException("登录账号已存在：" + username);
            }
            user.setUsername(username);
            user.setRealName(user.getRealName().trim());
            String rawPwd = StringUtils.hasText(user.getPassword()) ? user.getPassword() : "123456";
            if (rawPwd.length() < 6) {
                throw new BusinessException("初始密码长度不能少于 6 位");
            }
            user.setPassword(PasswordUtil.sha256(rawPwd));
            if (user.getStatus() == null) {
                user.setStatus(1);
            }
            userMapper.insert(user);
            return;
        }

        SysUser dbUser = userMapper.selectById(user.getId());
        if (dbUser == null) {
            throw new BusinessException("用户不存在");
        }
        Integer nextStatus = user.getStatus() != null ? user.getStatus() : dbUser.getStatus();
        boolean isSelf = dbUser.getId().equals(currentUserId);
        if (isSelf && nextStatus != null && nextStatus != 1) {
            throw new BusinessException("不能将当前登录的管理员设为离职/禁用");
        }
        if (isSelf && !"ADMIN".equals(user.getRole())) {
            throw new BusinessException("不能将当前登录的管理员降级为其他岗位");
        }

        boolean wasActiveAdmin = "ADMIN".equals(dbUser.getRole()) && Integer.valueOf(1).equals(dbUser.getStatus());
        boolean willStillBeActiveAdmin = "ADMIN".equals(user.getRole()) && Integer.valueOf(1).equals(nextStatus);
        if (wasActiveAdmin && !willStillBeActiveAdmin) {
            Long activeAdmins = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getRole, "ADMIN")
                    .eq(SysUser::getStatus, 1));
            if (activeAdmins != null && activeAdmins <= 1) {
                throw new BusinessException("系统至少需保留一名在职店长/管理员");
            }
        }

        dbUser.setRealName(user.getRealName().trim());
        dbUser.setRole(user.getRole());
        dbUser.setPhone(user.getPhone());
        dbUser.setStatus(nextStatus);
        userMapper.updateById(dbUser);
    }

    public void resetPassword(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setPassword(PasswordUtil.sha256("123456"));
        userMapper.updateById(user);
    }

    public Map<String, Object> getActiveStaffStats() {
        List<SysUser> activeUsers = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1));
        Map<String, Object> staffStats = new HashMap<>();
        staffStats.put("total", activeUsers.size());
        staffStats.put("admin", activeUsers.stream().filter(u -> "ADMIN".equals(u.getRole())).count());
        staffStats.put("pharmacist", activeUsers.stream().filter(u -> "PHARMACIST".equals(u.getRole())).count());
        staffStats.put("cashier", activeUsers.stream().filter(u -> "CASHIER".equals(u.getRole())).count());
        return staffStats;
    }
}
