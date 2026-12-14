package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.PackageItem;
import org.apache.ibatis.annotations.Mapper;

/** 套餐-项目关联 Mapper。 */
@Mapper
public interface PackageItemMapper extends BaseMapper<PackageItem> {
}
