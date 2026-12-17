package com.medicine.modules.pharmacist.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * DTO：采购入库单创建请求
 */
public class InboundCreateRequest {

    @NotNull(message = "请选择供应商")
    private Long supplierId;

    private String remark;

    @NotEmpty(message = "请至少添加一条入库药品明细")
    @Valid
    private List<Item> items;

    public static class Item {
        @NotNull(message = "请选择药品")
        private Long medicineId;
        @NotBlank(message = "请输入生产批号")
        private String batchNo;
        @NotNull(message = "请选择生产日期")
        private LocalDate manufactureDate;
        @NotNull(message = "请选择有效期至")
        private LocalDate expireDate;
        @NotNull(message = "请输入入库数量")
        @Min(value = 1, message = "入库数量必须大于0")
        private Integer quantity;
        @NotNull(message = "请输入进货单价")
        @DecimalMin(value = "0.00", message = "进货单价不能为负数")
        private BigDecimal unitPrice;

        public Long getMedicineId() { return medicineId; }
        public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }
        public String getBatchNo() { return batchNo; }
        public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
        public LocalDate getManufactureDate() { return manufactureDate; }
        public void setManufactureDate(LocalDate manufactureDate) { this.manufactureDate = manufactureDate; }
        public LocalDate getExpireDate() { return expireDate; }
        public void setExpireDate(LocalDate expireDate) { this.expireDate = expireDate; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }
}
