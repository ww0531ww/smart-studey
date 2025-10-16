package com.ww0531ww.smartlearning.service.impl;

import com.ww0531ww.smartlearning.entity.User;
import com.ww0531ww.smartlearning.mapper.UserMapper;
import com.ww0531ww.smartlearning.service.UserService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.stereotype.Service;

/**
 * 用户Service实现类
 * 实现用户相关的业务逻辑
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

} 