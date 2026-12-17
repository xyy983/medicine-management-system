package com.medicine.modules.cashier.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * DTO：销售出库单创建请求
 */
public class OutboundCreateRequest {

    private String customerName;
    private String prescriptionNote;

    @NotEmpty(message = "请至少选择一种药品")
    @Valid
    private List<Item> items;

    public static class Item {
        @NotNull(message = "请选择库存批次")
        private Long batchId;

        @NotNull(message = "请输入销售数量")
        @Min(value = 1, message = "销售数量必须大于0")
        private Integer quantity;

        public Long getBatchId() { return batchId; }
        public void setBatchId(Long batchId) { this.batchId = batchId; }
        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }
    }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getPrescriptionNote() { return prescriptionNote; }
    public void setPrescriptionNote(String prescriptionNote) { this.prescriptionNote = prescriptionNote; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }
}
