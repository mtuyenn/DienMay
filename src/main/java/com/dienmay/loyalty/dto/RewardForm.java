package com.dienmay.loyalty.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public class RewardForm {
    @NotBlank(message="Vui lòng nhập tên quà.") @Size(max=100,message="Tên quà tối đa 100 ký tự.")
    private String name;
    @NotBlank(message="Vui lòng nhập mô tả quà.") @Size(max=255,message="Mô tả tối đa 255 ký tự.")
    private String description;
    @NotNull(message="Vui lòng nhập điểm đổi.") @Min(value=1,message="Điểm đổi tối thiểu là 1.") @Max(value=1000000,message="Điểm đổi tối đa 1.000.000.")
    private Long pointsCost;
    @NotNull(message="Vui lòng nhập giá trị tham khảo.") @DecimalMin(value="1",message="Giá trị quà phải lớn hơn 0.")
    @DecimalMax(value="1000000",message="Giá trị tối đa 1.000.000đ.") @Digits(integer=7,fraction=0,message="Giá trị phải là số nguyên đồng.")
    private BigDecimal referenceValue;
    @NotNull(message="Vui lòng nhập tồn ban đầu.") @Min(value=0,message="Tồn quà không được âm.") @Max(value=100000,message="Tồn quà tối đa 100.000.")
    private Integer initialStock=0;
    private boolean active=true;
    @Pattern(regexp="PHYSICAL|VOUCHER",message="Loại quà không hợp lệ.") @NotNull
    private String rewardType="PHYSICAL";
    private Integer voucherPercent;
    private BigDecimal voucherMinOrder;
    private Integer voucherValidDays=30;
    public boolean isVoucher(){return "VOUCHER".equals(rewardType);}
    @AssertTrue(message="Quà vật phẩm tối đa 250.000đ; voucher tối đa 1.000.000đ và cần ít nhất 1 điểm cho mỗi 25đ giảm tối đa.")
    public boolean isRewardValueValid(){
        if(referenceValue==null||pointsCost==null)return true;
        return isVoucher()?referenceValue.compareTo(BigDecimal.valueOf(pointsCost).multiply(BigDecimal.valueOf(25)))<=0:referenceValue.compareTo(BigDecimal.valueOf(250000))<=0;
    }
    @AssertTrue(message="Voucher chỉ giảm 10%, 20% hoặc 30%; đơn tối thiểu từ 100.000đ, giảm tối đa không vượt mức giảm của đơn tối thiểu, hạn dùng 1–365 ngày.")
    public boolean isVoucherTermsValid(){
        if(!isVoucher())return true;
        return voucherPercent!=null&&java.util.Set.of(10,20,30).contains(voucherPercent)&&voucherMinOrder!=null
                &&voucherMinOrder.compareTo(BigDecimal.valueOf(100000))>=0&&voucherMinOrder.compareTo(new BigDecimal("1000000000"))<=0
                &&voucherMinOrder.stripTrailingZeros().scale()<=0&&voucherValidDays!=null&&voucherValidDays>=1&&voucherValidDays<=365
                &&referenceValue!=null&&referenceValue.compareTo(voucherMinOrder.multiply(BigDecimal.valueOf(voucherPercent)).divide(BigDecimal.valueOf(100)))<=0;
    }
    public String getRewardType(){return rewardType;}public void setRewardType(String value){rewardType=value;}
    public Integer getVoucherPercent(){return voucherPercent;}public void setVoucherPercent(Integer value){voucherPercent=value;}
    public BigDecimal getVoucherMinOrder(){return voucherMinOrder;}public void setVoucherMinOrder(BigDecimal value){voucherMinOrder=value;}
    public Integer getVoucherValidDays(){return voucherValidDays;}public void setVoucherValidDays(Integer value){voucherValidDays=value;}
    @NotBlank(message="Yêu cầu thêm quà không hợp lệ.")
    @Pattern(regexp="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}",message="Yêu cầu thêm quà không hợp lệ. Vui lòng mở lại trang.")
    private String submissionToken=UUID.randomUUID().toString();
    public String getName(){return name;}public void setName(String value){name=value;}
    public String getDescription(){return description;}public void setDescription(String value){description=value;}
    public Long getPointsCost(){return pointsCost;}public void setPointsCost(Long value){pointsCost=value;}
    public BigDecimal getReferenceValue(){return referenceValue;}public void setReferenceValue(BigDecimal value){referenceValue=value;}
    public Integer getInitialStock(){return initialStock;}public void setInitialStock(Integer value){initialStock=value;}
    public boolean isActive(){return active;}public void setActive(boolean value){active=value;}
    public String getSubmissionToken(){return submissionToken;}public void setSubmissionToken(String value){submissionToken=value;}
}
