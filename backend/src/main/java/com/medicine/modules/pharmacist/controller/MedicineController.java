package com.medicine.modules.pharmacist.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.service.MedicineService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 药师模块控制器：药品档案管理
 */
@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private final MedicineService medicineService;

    public MedicineController(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    @GetMapping
    @RequireRole({"ADMIN", "PHARMACIST", "CASHIER"})
    public Result<List<MedInfo>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Long categoryId) {
        return Result.success(medicineService.listMedicinesWithStock(keyword, categoryId));
    }

    @PostMapping
    @RequireRole({"PHARMACIST"})
    public Result<Void> save(@RequestBody MedInfo medInfo) {
        medicineService.saveMedicine(medInfo);
        return Result.success("保存成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole({"PHARMACIST"})
    public Result<Void> delete(@PathVariable Long id) {
        medicineService.deleteMedicine(id);
        return Result.success("删除成功", null);
    }
}
