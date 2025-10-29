package com.ww0531ww.smartlearning.service;

import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ww0531ww.smartlearning.vo.StartExamVo;
import com.ww0531ww.smartlearning.vo.SubmitAnswerVo;

import java.util.List;

/**
 * 考试服务接口
 */
public interface ExamService extends IService<ExamRecord> {

    /**
     * 创建和保存考试记录（开始考试）
     * @param startExamVo 考试开始信息
     * @return 考试记录
     */
    ExamRecord saveExam(StartExamVo startExamVo);

    /**
     * 根据ID获取考试记录
     * @param id 考试记录ID
     * @return 考试记录
     */
    ExamRecord getExamRecordById(Integer id);

    /**
     * 提交考试（结束考试）
     * @param examRecordId 考试记录ID
     * @param answers 考试答案
     */
    void submitExam(Integer examRecordId, List<SubmitAnswerVo> answers) throws InterruptedException;

    /**
     * ai智能判卷
     *
     * @param examRecordId 考试记录ID
     */
    ExamRecord gradeExam(Integer examRecordId) throws InterruptedException;
}
 