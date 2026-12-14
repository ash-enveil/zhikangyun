package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.CheckupItem;
import org.apache.ibatis.annotations.Mapper;

/** 体检项目 Mapper，全部用 BaseMapper 自带方法就够。 */
@Mapper
public interface CheckupItemMapper extends BaseMapper<CheckupItem> {
}
