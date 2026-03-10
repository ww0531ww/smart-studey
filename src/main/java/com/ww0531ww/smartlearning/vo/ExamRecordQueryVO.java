package com.ww0531ww.smartlearning.vo;

import lombok.Data;

/**
 * 考试记录查询参数
 */
@Data
public class ExamRecordQueryVO {
    private String studentName;
    private Integer status;
    private String startDate;
    private String endDate;
}
