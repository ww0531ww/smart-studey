package com.ww0531ww.smartlearning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.entity.AnswerRecord;
import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.ww0531ww.smartlearning.entity.Paper;
import com.ww0531ww.smartlearning.mapper.ExamRecordMapper;
import com.ww0531ww.smartlearning.service.AnswerRecordService;
import com.ww0531ww.smartlearning.service.ExamRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.service.PaperService;
import com.ww0531ww.smartlearning.vo.ExamRankingVO;
import com.ww0531ww.smartlearning.vo.ExamRecordQueryVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 考试记录Service实现类
 * 实现考试记录相关的业务逻辑
 */
@Service
@RequiredArgsConstructor
public class ExamRecordServiceImpl extends ServiceImpl<ExamRecordMapper, ExamRecord> implements ExamRecordService {

    private final ExamRecordMapper examRecordMapper;
    private final PaperService paperService;
    private final AnswerRecordService answerRecordService;

    /**
     * 分页查询考试记录
     * @param page 页码
     * @param size 每页大小
     * @param examRecordQueryVO 查询参数
     * @return 分页结果
     */
    @Override
    public Page<ExamRecord> pageQueryExamRecord(Integer page, Integer size, ExamRecordQueryVO examRecordQueryVO) {
        // 分页查询考试记录
        Page<ExamRecord> examRecordPage = new Page<>(page, size);
        LambdaQueryWrapper<ExamRecord> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(!ObjectUtils.isEmpty(examRecordQueryVO.getStudentName()),
                ExamRecord::getStudentName, examRecordQueryVO.getStudentName());
        if (examRecordQueryVO.getStatus() != null){
            String strStatus = switch (examRecordQueryVO.getStatus()) {
                case 0 -> "进行中";
                case 1 -> "已完成";
                case 2 -> "已批阅";
                default -> null;
            };
            queryWrapper.eq(ExamRecord::getStatus, strStatus);
        }
        queryWrapper.ge(!ObjectUtils.isEmpty(examRecordQueryVO.getStartDate()),
                ExamRecord::getStartTime, examRecordQueryVO.getStartDate());
        queryWrapper.le(!ObjectUtils.isEmpty(examRecordQueryVO.getEndDate()),
                ExamRecord::getEndTime, examRecordQueryVO.getEndDate());
        page(examRecordPage, queryWrapper);
        // 如果查询记录为空，则返回
        if (ObjectUtils.isEmpty(examRecordPage.getRecords())) {
            log.debug("查询考试记录为空！");
            return examRecordPage;
        }
        // 提取出试卷id，需要查询试卷对象获取试卷总分
        List<Integer> paperIds = examRecordPage.getRecords().stream().map(ExamRecord::getExamId).distinct().toList();
        Map<Long, Paper> paperMap = paperService.listByIds(paperIds).stream().collect(Collectors.toMap(Paper::getId, paper -> paper));
        // 填充试卷对象
        examRecordPage.getRecords()
                .forEach(examRecord -> examRecord.setPaper(paperMap.get(examRecord.getExamId().longValue())));
        return examRecordPage;
    }

    /**
     * 删除考试记录
     * @param id 考试记录id
     */
    @Transactional
    @Override
    public void deleteExamRecord(Integer id) {
        // 判断考试记录状态，状态为进行中则无法删除
        ExamRecord examRecord = getById(id);
        if ("进行中".equals(examRecord.getStatus())) {
            throw new RuntimeException("考试进行中，无法删除！");
        }
        // 先删除answer_record表关联的数据
        answerRecordService.remove(new QueryWrapper<AnswerRecord>().eq("exam_record_id", id));
        // 删除考试记录
        removeById(id);
    }

    /**
     * 获取考试排名
     * @param paperId 试卷id
     * @param limit 排行榜限制数量
     * @return 排行榜列表
     */
    @Override
    public List<ExamRankingVO> examRank(Integer paperId, Integer limit) {
        // 查询考试记录
        LambdaQueryWrapper<ExamRecord> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(paperId != null, ExamRecord::getExamId, paperId);
        queryWrapper.eq(ExamRecord::getStatus, "已批阅");
        queryWrapper.orderByDesc(ExamRecord::getScore);
        StringBuilder lastSql = new StringBuilder(",end_time-start_time asc ");
        // 如果传递了限制数量，则添加limit
        if (limit != null) {
            lastSql.append("limit ").append(limit);
        }
        queryWrapper.last(lastSql.toString());
        List<ExamRecord> examRecords = list(queryWrapper);
        // 如果查询记录为空，则返回
        if (ObjectUtils.isEmpty(examRecords)) {
            log.debug("该条件下考试记录为空！");
            return Collections.emptyList();
        }
        // 获取已查到考试记录的试卷id集合
        List<Integer> paperIds = examRecords.stream().map(ExamRecord::getExamId).distinct().toList();
        // 根据id集合查询试卷集合，转换成<试卷id,试卷>的map
        Map<Long, Paper> paperMap = paperService.listByIds(paperIds).stream().collect(Collectors.toMap(Paper::getId, paper -> paper));
        ArrayList<ExamRankingVO> examRankingVOS = new ArrayList<>(examRecords.size());
        // 遍历考试记录集合
        for (ExamRecord examRecord : examRecords) {
            // 填充要返回的对象
            ExamRankingVO examRankingVO = new ExamRankingVO();
            BeanUtils.copyProperties(examRecord, examRankingVO);
            Paper paper = paperMap.get(examRecord.getExamId().longValue());
            examRankingVO.setPaperName(paper.getName());
            examRankingVO.setPaperTotalScore(paper.getTotalScore());
            Duration duration = Duration.between(examRecord.getStartTime(), examRecord.getEndTime());
            examRankingVO.setDuration(duration.toMinutes());
            examRankingVOS.add(examRankingVO);
        }
        return examRankingVOS;
    }
}