package com.ww0531ww.smartlearning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ww0531ww.smartlearning.vo.ExamRankingVO;
import com.ww0531ww.smartlearning.vo.ExamRecordQueryVO;

import java.util.List;

/**
 * 考试记录Service接口
 * 定义考试记录相关的业务方法
 */
public interface ExamRecordService extends IService<ExamRecord> {

    /**
     * 分页查询考试记录
     * @param page 当前页码
     * @param size 每页大小
     * @param examRecordQueryVO 查询参数
     * @return 分页结果
     */
    Page<ExamRecord> pageQueryExamRecord(Integer page, Integer size, ExamRecordQueryVO examRecordQueryVO);

    /**
     * 删除考试记录
     * @param id 考试记录ID
     */
    void deleteExamRecord(Integer id);

    /**
     * 考试排行榜
     * @param paperId 试卷ID
     * @param limit 排行榜数量
     * @return 排行榜结果
     */
    List<ExamRankingVO> examRank(Integer paperId, Integer limit);
}