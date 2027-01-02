package com.dienmay.common.address;

/** Các trường địa chỉ hai cấp dùng chung cho hồ sơ, đặt hàng và đổi quà. */
public class AddressFields {
    private String provinceCode;
    private String wardCode;
    private String streetAddress;
    private boolean structuredAddress;
    public String getProvinceCode(){return provinceCode;}
    public void setProvinceCode(String value){provinceCode=value;}
    public String getWardCode(){return wardCode;}
    public void setWardCode(String value){wardCode=value;}
    public String getStreetAddress(){return streetAddress;}
    public void setStreetAddress(String value){streetAddress=value;}
    public boolean isStructuredAddress(){return structuredAddress;}
    public void setStructuredAddress(boolean value){structuredAddress=value;}
}
