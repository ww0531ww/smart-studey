package com.ww0531ww.smartlearning.service;


import com.ww0531ww.smartlearning.vo.StatsVo;

/**
 * 统计数据服务接口
 */
public interface StatsService {
    
    /**
     * 获取系统统计数据
     * @return 统计数据DTO
     */
    StatsVo getSystemStats();
} 