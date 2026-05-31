package plus.gaga.middleware.sdk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.domain.entity.ReviewRecord;
import plus.gaga.middleware.sdk.mapper.ReviewRecordMapper;
import plus.gaga.middleware.sdk.service.ReviewRecordService;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@ConditionalOnBean(DataSource.class)
public class ReviewRecordServiceImpl implements ReviewRecordService {

    @Autowired
    private ReviewRecordMapper reviewRecordMapper;

    @Override
    public void saveRecord(String repoUrl, int prNumber, String prTitle, String taskId) {
        // 检查是否已存在
        LambdaQueryWrapper<ReviewRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReviewRecord::getRepoUrl, repoUrl)
               .eq(ReviewRecord::getPrNumber, prNumber);
        ReviewRecord existing = reviewRecordMapper.selectOne(wrapper);

        if (existing != null) {
            // 更新已有记录
            existing.setTaskId(taskId);
            existing.setPrTitle(prTitle);
            existing.setStatus("running");
            reviewRecordMapper.updateById(existing);
        } else {
            // 插入新记录
            ReviewRecord record = new ReviewRecord();
            record.setRepoUrl(repoUrl);
            record.setPrNumber(prNumber);
            record.setPrTitle(prTitle);
            record.setTaskId(taskId);
            record.setStatus("running");
            reviewRecordMapper.insert(record);
        }
    }

    @Override
    public void updateStatus(String taskId, String status) {
        LambdaUpdateWrapper<ReviewRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ReviewRecord::getTaskId, taskId)
               .set(ReviewRecord::getStatus, status);
        reviewRecordMapper.update(null, wrapper);
    }

    @Override
    public void updateResult(String taskId, String resultJson) {
        LambdaUpdateWrapper<ReviewRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ReviewRecord::getTaskId, taskId)
               .set(ReviewRecord::getResultJson, resultJson)
               .set(ReviewRecord::getStatus, "completed");
        reviewRecordMapper.update(null, wrapper);
    }

    @Override
    public Map<String, Object> getRecord(String repoUrl, int prNumber) {
        LambdaQueryWrapper<ReviewRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReviewRecord::getRepoUrl, repoUrl)
               .eq(ReviewRecord::getPrNumber, prNumber);
        ReviewRecord record = reviewRecordMapper.selectOne(wrapper);

        if (record == null) {
            return null;
        }
        return convertToMap(record);
    }

    @Override
    public Map<String, Object> getRecordByTaskId(String taskId) {
        LambdaQueryWrapper<ReviewRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReviewRecord::getTaskId, taskId);
        ReviewRecord record = reviewRecordMapper.selectOne(wrapper);

        if (record == null) {
            return null;
        }
        return convertToMap(record);
    }

    private Map<String, Object> convertToMap(ReviewRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("repoUrl", record.getRepoUrl());
        map.put("prNumber", record.getPrNumber());
        map.put("prTitle", record.getPrTitle());
        map.put("taskId", record.getTaskId());
        map.put("status", record.getStatus());
        map.put("resultJson", record.getResultJson());
        map.put("createTime", record.getCreateTime());
        map.put("updateTime", record.getUpdateTime());
        return map;
    }
}
