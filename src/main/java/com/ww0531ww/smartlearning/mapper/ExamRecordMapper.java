package com.ww0531ww.smartlearning.mapper;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ww0531ww.smartlearning.vo.ExamRecordQueryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExamRecordMapper extends BaseMapper<ExamRecord> {

}