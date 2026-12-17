package com.medicine.modules.pharmacist.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medicine.common.BusinessException;
import com.medicine.modules.pharmacist.entity.MedCategory;
import com.medicine.modules.pharmacist.entity.MedInbound;
import com.medicine.modules.pharmacist.entity.MedInboundItem;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import com.medicine.modules.pharmacist.entity.MedSupplier;
import com.medicine.modules.pharmacist.mapper.MedCategoryMapper;
import com.medicine.modules.pharmacist.mapper.MedInboundItemMapper;
import com.medicine.modules.pharmacist.mapper.MedInboundMapper;
import com.medicine.modules.pharmacist.mapper.MedInfoMapper;
import com.medicine.modules.pharmacist.mapper.MedStockBatchMapper;
import com.medicine.modules.pharmacist.mapper.MedSupplierMapper;
import com.medicine.shared.task.service.AlertTaskService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

/**
 * 药师模块服务层：药品档案、分类与供应商基础资料管理
 */
@Service
public class MedicineService {

    private final MedInfoMapper medInfoMapper;
    private final MedCategoryMapper categoryMapper;
    private final MedSupplierMapper supplierMapper;
    private final MedStockBatchMapper batchMapper;
    private final MedInboundMapper inboundMapper;
    private final MedInboundItemMapper inboundItemMapper;
    private final AlertTaskService alertTaskService;

    public MedicineService(MedInfoMapper medInfoMapper,
                           MedCategoryMapper categoryMapper,
                           MedSupplierMapper supplierMapper,
                           MedStockBatchMapper batchMapper,
                           MedInboundMapper inboundMapper,
                           MedInboundItemMapper inboundItemMapper,
                           AlertTaskService alertTaskService) {
        this.medInfoMapper = medInfoMapper;
        this.categoryMapper = categoryMapper;
        this.supplierMapper = supplierMapper;
        this.batchMapper = batchMapper;
        this.inboundMapper = inboundMapper;
        this.inboundItemMapper = inboundItemMapper;
        this.alertTaskService = alertTaskService;
    }

    public List<MedInfo> listMedicinesWithStock(String keyword, Long categoryId) {
        return medInfoMapper.selectMedicineWithStock(keyword, categoryId);
    }

    public MedInfo getMedicineOrThrow(Long medicineId) {
        if (medicineId == null) {
            throw new BusinessException("请选择药品");
        }
        MedInfo med = medInfoMapper.selectById(medicineId);
        if (med == null) {
            throw new BusinessException("药品不存在");
        }
        return med;
    }

    public void saveMedicine(MedInfo medInfo) {
        if (!StringUtils.hasText(medInfo.getCode()) || !StringUtils.hasText(medInfo.getName())) {
            throw new BusinessException("药品编码和药品名称不能为空");
        }
        if (medInfo.getCategoryId() == null || categoryMapper.selectById(medInfo.getCategoryId()) == null) {
            throw new BusinessException("请选择有效的药品分类");
        }
        if (!StringUtils.hasText(medInfo.getSpec()) || !StringUtils.hasText(medInfo.getManufacturer())) {
            throw new BusinessException("规格和生产厂家不能为空");
        }
        if (medInfo.getPurchasePrice() != null && medInfo.getPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("参考进价不能为负数");
        }
        if (medInfo.getRetailPrice() != null && medInfo.getRetailPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("建议零售价不能为负数");
        }
        if (medInfo.getMinStock() != null && medInfo.getMinStock() < 0) {
            throw new BusinessException("预警下限不能为负数");
        }

        String trimmedCode = medInfo.getCode().trim();
        medInfo.setCode(trimmedCode);
        medInfo.setName(medInfo.getName().trim());
        medInfo.setSpec(medInfo.getSpec().trim());
        medInfo.setManufacturer(medInfo.getManufacturer().trim());
        if (!StringUtils.hasText(medInfo.getUnit())) {
            medInfo.setUnit("盒");
        } else {
            medInfo.setUnit(medInfo.getUnit().trim());
        }
        if (medInfo.getIsPrescription() == null) {
            medInfo.setIsPrescription(0);
        }
        if (medInfo.getPurchasePrice() == null) {
            medInfo.setPurchasePrice(BigDecimal.ZERO);
        }
        if (medInfo.getRetailPrice() == null) {
            medInfo.setRetailPrice(BigDecimal.ZERO);
        }
        if (medInfo.getMinStock() == null) {
            medInfo.setMinStock(20);
        }
        if (medInfo.getStatus() == null) {
            medInfo.setStatus(1);
        } else if (medInfo.getStatus() != 0 && medInfo.getStatus() != 1) {
            throw new BusinessException("药品销售状态参数不合法");
        }

        LambdaQueryWrapper<MedInfo> codeQuery = new LambdaQueryWrapper<MedInfo>()
                .eq(MedInfo::getCode, trimmedCode);
        if (medInfo.getId() != null) {
            codeQuery.ne(MedInfo::getId, medInfo.getId());
        }
        Long exists = medInfoMapper.selectCount(codeQuery);
        if (exists != null && exists > 0) {
            throw new BusinessException("药品编码已存在：" + trimmedCode);
        }

        if (medInfo.getId() == null) {
            medInfoMapper.insert(medInfo);
        } else {
            if (medInfoMapper.selectById(medInfo.getId()) == null) {
                throw new BusinessException("药品档案不存在");
            }
            medInfoMapper.updateById(medInfo);
        }
    }

    public void deleteMedicine(Long id) {
        Long activeBatchCount = batchMapper.selectCount(new LambdaQueryWrapper<MedStockBatch>()
                .eq(MedStockBatch::getMedicineId, id)
                .gt(MedStockBatch::getQuantity, 0));
        if (activeBatchCount != null && activeBatchCount > 0) {
            throw new BusinessException("该药品仍有库存，不可删除（可编辑设为停售）");
        }
        Long anyBatchCount = batchMapper.selectCount(new LambdaQueryWrapper<MedStockBatch>()
                .eq(MedStockBatch::getMedicineId, id));
        Long inboundCount = inboundItemMapper.selectCount(new LambdaQueryWrapper<MedInboundItem>()
                .eq(MedInboundItem::getMedicineId, id));
        if ((anyBatchCount != null && anyBatchCount > 0)
                || (inboundCount != null && inboundCount > 0)
                || alertTaskService.hasTasksForMedicine(id)) {
            throw new BusinessException("该药品存在历史批次、出入库或预警记录，不可物理删除（请编辑设为停售）");
        }
        medInfoMapper.deleteById(id);
    }

    public List<MedCategory> listCategories() {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<MedCategory>().orderByAsc(MedCategory::getSortOrder));
    }

    public void saveCategory(MedCategory category) {
        if (!StringUtils.hasText(category.getName())) {
            throw new BusinessException("分类名称不能为空");
        }
        String name = category.getName().trim();
        category.setName(name);
        LambdaQueryWrapper<MedCategory> dupQuery = new LambdaQueryWrapper<MedCategory>()
                .eq(MedCategory::getName, name);
        if (category.getId() != null) {
            dupQuery.ne(MedCategory::getId, category.getId());
        }
        Long exists = categoryMapper.selectCount(dupQuery);
        if (exists != null && exists > 0) {
            throw new BusinessException("分类名称已存在：" + name);
        }
        if (category.getSortOrder() == null) {
            category.setSortOrder(0);
        }
        if (category.getId() == null) {
            categoryMapper.insert(category);
        } else {
            categoryMapper.updateById(category);
        }
    }

    public void deleteCategory(Long id) {
        Long count = medInfoMapper.selectCount(new LambdaQueryWrapper<MedInfo>().eq(MedInfo::getCategoryId, id));
        if (count != null && count > 0) {
            throw new BusinessException("该分类下存在药品档案，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    public List<MedSupplier> listSuppliers(String keyword) {
        LambdaQueryWrapper<MedSupplier> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(MedSupplier::getName, keyword)
                   .or()
                   .like(MedSupplier::getContactPerson, keyword);
        }
        wrapper.orderByDesc(MedSupplier::getId);
        return supplierMapper.selectList(wrapper);
    }

    public void saveSupplier(MedSupplier supplier) {
        if (!StringUtils.hasText(supplier.getName())) {
            throw new BusinessException("供应商名称不能为空");
        }
        supplier.setName(supplier.getName().trim());
        if (supplier.getStatus() == null) {
            supplier.setStatus(1);
        } else if (supplier.getStatus() != 0 && supplier.getStatus() != 1) {
            throw new BusinessException("供应商状态参数不合法");
        }
        if (supplier.getId() == null) {
            supplierMapper.insert(supplier);
        } else {
            if (supplierMapper.selectById(supplier.getId()) == null) {
                throw new BusinessException("供应商不存在");
            }
            supplierMapper.updateById(supplier);
        }
    }

    public void deleteSupplier(Long id) {
        Long inboundCount = inboundMapper.selectCount(new LambdaQueryWrapper<MedInbound>()
                .eq(MedInbound::getSupplierId, id));
        Long batchCount = batchMapper.selectCount(new LambdaQueryWrapper<MedStockBatch>()
                .eq(MedStockBatch::getSupplierId, id));
        if ((inboundCount != null && inboundCount > 0) || (batchCount != null && batchCount > 0)) {
            throw new BusinessException("该供应商存在历史采购入库或库存批次记录，不可物理删除（请编辑设为已停用）");
        }
        supplierMapper.deleteById(id);
    }
}
