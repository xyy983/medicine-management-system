package com.medicine.modules.pharmacist.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.entity.MedCategory;
import com.medicine.modules.pharmacist.service.MedicineService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 药师模块控制器：药品分类管理
 */
@RestController
@RequestMapping("/api/categories")
@RequireRole({"PHARMACIST"})
public class CategoryController {

    private final MedicineService medicineService;

    public CategoryController(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    @GetMapping
    public Result<List<MedCategory>> list() {
        return Result.success(medicineService.listCategories());
    }

    @PostMapping
    public Result<Void> save(@RequestBody MedCategory category) {
        medicineService.saveCategory(category);
        return Result.success("保存成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        medicineService.deleteCategory(id);
        return Result.success("删除成功", null);
    }
}
