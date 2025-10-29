package com.ww0531ww.smartlearning.service;

import com.ww0531ww.smartlearning.entity.Paper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ww0531ww.smartlearning.vo.AiPaperVo;
import com.ww0531ww.smartlearning.vo.PaperVo;

import java.util.List;

/**
 * 试卷服务接口
 */
public interface PaperService extends IService<Paper> {

    /**
     * 根据条件查询试卷
     * @param name 试卷名称
     * @param status 试卷状态
     * @return 试卷列表
     */
    List<Paper> findPaperByConditions(String name, String status);

    /**
     * 根据ID查询试卷
     * @param id 试卷ID
     * @return 试卷
     */
    Paper findPaperById(Integer id);

    /**
     * 创建试卷
     * @param paperVo 试卷信息
     * @return 创建的试卷
     */
    Paper createPaper(PaperVo paperVo);

    /**
     * 智能组卷
     * @param aiPaperVo 智能试卷信息
     * @return 创建的智能试卷
     */
    Paper aiCreatePaper(AiPaperVo aiPaperVo);

    /**
     * 修改试卷
     * @param id 试卷ID
     * @param paperVo 试卷信息
     * @return 修改后的试卷
     */
    Paper updatePaper(Integer id, PaperVo paperVo);

    /**
     * 删除试卷
     * @param id 试卷ID
     */
    void deleteById(Integer id);
}