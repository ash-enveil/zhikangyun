package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.AiLog;
import org.apache.ibatis.annotations.Mapper;

/** AI 调用日志 Mapper。 */
@Mapper
public interface AiLogMapper extends BaseMapper<AiLog> {
}
