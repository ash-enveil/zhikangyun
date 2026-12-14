package com.zhikang.controller;

import com.zhikang.annotation.RequireRole;
import com.zhikang.common.MyMessage;
import com.zhikang.common.PageResult;
import com.zhikang.common.Roles;
import com.zhikang.dto.PackageSaveRequest;
import com.zhikang.entity.CheckupItem;
import com.zhikang.entity.CheckupPackage;
import com.zhikang.service.PackageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 套餐与项目控制器。 */
@Slf4j
@RestController
@RequestMapping("/api")
public class PackageController {

    @Autowired
    private PackageService packageService;

    // ---------- 套餐 ----------

    @GetMapping("/package/page")
    public MyMessage<PageResult<CheckupPackage>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String gender) {
        log.info("PackageController.page - 第 {} 页，关键字 {}", current, keyword);
        return MyMessage.ok(PageResult.of(packageService.page(current, size, keyword, gender)));
    }

    @GetMapping("/package/list")
    public MyMessage<List<CheckupPackage>> list() {
        log.info("PackageController.list - 查询全部上架套餐");
        return MyMessage.ok(packageService.listAll());
    }

    @GetMapping("/package/{id}")
    public MyMessage<Map<String, Object>> detail(@PathVariable Long id) {
        log.info("PackageController.detail - 查询套餐 {}", id);
        return MyMessage.ok(packageService.detail(id));
    }

    /** 新增套餐（管理员/医生；员工禁止） */
    @PostMapping("/package")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<CheckupPackage> add(@RequestBody PackageSaveRequest req) {
        log.info("PackageController.add - 新增套餐 {}", req.getPackageName());
        req.setId(null);
        return MyMessage.ok("新增成功", packageService.save(req));
    }

    /** 修改套餐（管理员/医生；员工禁止） */
    @PutMapping("/package")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<CheckupPackage> update(@RequestBody PackageSaveRequest req) {
        log.info("PackageController.update - 修改套餐 {}", req.getId());
        return MyMessage.ok("修改成功", packageService.save(req));
    }

    /** 删除套餐（管理员/医生；员工禁止） */
    @DeleteMapping("/package/{id}")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<Void> delete(@PathVariable Long id) {
        log.info("PackageController.delete - 删除套餐 {}", id);
        packageService.delete(id);
        return MyMessage.ok("删除成功", null);
    }

    // ---------- 项目字典 ----------

    @GetMapping("/item/list")
    public MyMessage<List<CheckupItem>> itemList(@RequestParam(required = false) String category) {
        log.info("PackageController.itemList - 查询项目字典，分类 {}", category);
        return MyMessage.ok(packageService.listItems(category));
    }

    @GetMapping("/item/categories")
    public MyMessage<List<String>> categories() {
        log.info("PackageController.categories - 查询项目分类");
        return MyMessage.ok(packageService.listCategories());
    }
}
