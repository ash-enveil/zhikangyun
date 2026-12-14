package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 套餐-项目关联实体。 */
@Data
@TableName("package_item")
public class PackageItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long packageId;

    private Long itemId;
}
