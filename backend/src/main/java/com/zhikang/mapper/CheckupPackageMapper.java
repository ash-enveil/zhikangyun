package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.CheckupPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 体检套餐 Mapper。 */
@Mapper
public interface CheckupPackageMapper extends BaseMapper<CheckupPackage> {

    /** 查套餐包含哪些项目（详情弹窗/编辑对话框展示用，带 itemId 便于编辑删除） */
    @Select("SELECT pi.id AS packageItemId, i.id AS itemId, i.item_code AS itemCode, i.item_name AS itemName, i.category, " +
            "i.unit, i.ref_min AS refMin, i.ref_max AS refMax, i.description " +
            "FROM package_item pi JOIN checkup_item i ON pi.item_id = i.id " +
            "WHERE pi.package_id = #{packageId} ORDER BY i.id")
    List<Map<String, Object>> selectItemsOfPackage(@Param("packageId") Long packageId);

    /** 每个套餐包含多少项目（列表页显示"共 X 项"） */
    @Select("SELECT package_id AS packageId, COUNT(*) AS itemCount FROM package_item GROUP BY package_id")
    List<Map<String, Object>> countItemsGroupByPackage();
}
