package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhikang.common.BizException;
import com.zhikang.dto.PackageSaveRequest;
import com.zhikang.entity.CheckupItem;
import com.zhikang.entity.CheckupPackage;
import com.zhikang.entity.PackageItem;
import com.zhikang.mapper.CheckupItemMapper;
import com.zhikang.mapper.CheckupPackageMapper;
import com.zhikang.mapper.PackageItemMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 体检项目与套餐服务。 */
@Slf4j
@Service
public class PackageService {

    @Autowired
    private CheckupPackageMapper packageMapper;

    @Autowired
    private CheckupItemMapper itemMapper;

    @Autowired
    private PackageItemMapper packageItemMapper;

    /** 套餐分页列表 */
    public IPage<CheckupPackage> page(Integer current, Integer size, String keyword, String gender) {
        log.info("PackageService.page - 第 {} 页，关键字 {}，性别 {}", current, keyword, gender);
        LambdaQueryWrapper<CheckupPackage> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(CheckupPackage::getPackageName, keyword);
        }
        if (gender != null && !gender.isBlank() && !"全部".equals(gender)) {
            // 通用套餐男女都能选
            wrapper.and(w -> w.eq(CheckupPackage::getSuitableGender, gender)
                    .or().eq(CheckupPackage::getSuitableGender, "通用"));
        }
        wrapper.orderByAsc(CheckupPackage::getId);
        return packageMapper.selectPage(new Page<>(current, size), wrapper);
    }

    /** 全部上架套餐（AI 推荐时把候选集喂给模型，避免它推荐不存在的套餐） */
    public List<CheckupPackage> listAll() {
        log.info("PackageService.listAll - 查询全部上架套餐");
        return packageMapper.selectList(new LambdaQueryWrapper<CheckupPackage>()
                .eq(CheckupPackage::getStatus, 1).orderByAsc(CheckupPackage::getId));
    }

    /** 套餐详情（含项目清单） */
    public Map<String, Object> detail(Long id) {
        log.info("PackageService.detail - 查询套餐 {}", id);
        CheckupPackage pkg = packageMapper.selectById(id);
        if (pkg == null) {
            throw BizException.param("套餐不存在");
        }
        List<Map<String, Object>> items = packageMapper.selectItemsOfPackage(id);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("pkg", pkg);
        result.put("items", items);
        result.put("itemCount", items.size());
        return result;
    }

    /**
     * 新增/修改套餐（含套餐内项目）。
     *
     * <p>先保存套餐本身，再用 itemIds 重建 package_item 关联（先删后插），
     * 这样套餐项目的新增/编辑/删除在界面上维护完、一次性提交即可。
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckupPackage save(PackageSaveRequest req) {
        log.info("PackageService.save - 保存套餐 {}，项目 {} 项", req.getPackageName(),
                req.getItemIds() == null ? 0 : req.getItemIds().size());
        if (req.getPackageName() == null || req.getPackageName().isBlank()) {
            throw BizException.param("套餐名称不能为空");
        }

        CheckupPackage pkg = new CheckupPackage();
        pkg.setId(req.getId());
        pkg.setPackageCode(req.getPackageCode());
        pkg.setPackageName(req.getPackageName());
        pkg.setSuitableGender(req.getSuitableGender());
        pkg.setAgeMin(req.getAgeMin());
        pkg.setAgeMax(req.getAgeMax());
        pkg.setPrice(req.getPrice());
        pkg.setDescription(req.getDescription());
        pkg.setStatus(req.getStatus());

        if (pkg.getId() == null) {
            if (pkg.getStatus() == null) {
                pkg.setStatus(1);
            }
            pkg.setCreateTime(LocalDateTime.now());
            packageMapper.insert(pkg);
        } else {
            packageMapper.updateById(pkg);
        }

        // 重建套餐-项目关联
        packageItemMapper.delete(new LambdaQueryWrapper<PackageItem>()
                .eq(PackageItem::getPackageId, pkg.getId()));
        if (req.getItemIds() != null) {
            for (Long itemId : req.getItemIds()) {
                if (itemId == null) {
                    continue;
                }
                PackageItem pi = new PackageItem();
                pi.setPackageId(pkg.getId());
                pi.setItemId(itemId);
                packageItemMapper.insert(pi);
            }
        }
        return pkg;
    }

    /** 删除套餐（连带删除套餐-项目关联，避免留下孤儿数据） */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        log.info("PackageService.delete - 删除套餐 {}", id);
        packageItemMapper.delete(new LambdaQueryWrapper<PackageItem>()
                .eq(PackageItem::getPackageId, id));
        packageMapper.deleteById(id);
    }

    /** 全部体检项目（报告录入、套餐编辑时选项目用） */
    public List<CheckupItem> listItems(String category) {
        log.info("PackageService.listItems - 查询项目字典，分类 {}", category);
        LambdaQueryWrapper<CheckupItem> wrapper = new LambdaQueryWrapper<>();
        if (category != null && !category.isBlank()) {
            wrapper.eq(CheckupItem::getCategory, category);
        }
        wrapper.orderByAsc(CheckupItem::getId);
        return itemMapper.selectList(wrapper);
    }

    /** 所有项目分类（前端筛选用） */
    public List<String> listCategories() {
        log.info("PackageService.listCategories - 查询项目分类");
        return itemMapper.selectList(null).stream()
                .map(CheckupItem::getCategory)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }
}
