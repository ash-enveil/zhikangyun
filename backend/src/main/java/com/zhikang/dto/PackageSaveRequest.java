package com.zhikang.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 套餐保存请求。
 *
 * <p>除了套餐本身字段，额外带上 itemIds（套餐内项目 ID 列表），
 * 后端保存套餐时据此重建 package_item 关联，实现套餐项目的一次性增删改。
 */
@Data
public class PackageSaveRequest {

    private Long id;

    private String packageCode;

    private String packageName;

    /** 男 / 女 / 通用 */
    private String suitableGender;

    private Integer ageMin;

    private Integer ageMax;

    private BigDecimal price;

    private String description;

    /** 1 上架，0 下架 */
    private Integer status;

    /** 套餐内项目 ID 列表 */
    private List<Long> itemIds;
}
