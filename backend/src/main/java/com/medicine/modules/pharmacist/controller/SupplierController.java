package com.medicine.modules.pharmacist.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.entity.MedSupplier;
import com.medicine.modules.pharmacist.service.MedicineService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 药师模块控制器：供应商管理
 */
@RestController
@RequestMapping("/api/suppliers")
@RequireRole({"PHARMACIST"})
public class SupplierController {

    private final MedicineService medicineService;

    public SupplierController(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    @GetMapping
    public Result<List<MedSupplier>> list(@RequestParam(required = false) String keyword) {
        return Result.success(medicineService.listSuppliers(keyword));
    }

    @PostMapping
    public Result<Void> save(@RequestBody MedSupplier supplier) {
        medicineService.saveSupplier(supplier);
        return Result.success("保存成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        medicineService.deleteSupplier(id);
        return Result.success("删除成功", null);
    }
}
