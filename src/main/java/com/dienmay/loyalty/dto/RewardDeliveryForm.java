package com.dienmay.loyalty.dto;

public class RewardDeliveryForm extends com.dienmay.common.address.AddressFields {
    private String deliveryMethod="PICKUP";
    private String receiverName;
    private String receiverPhone;
    private String deliveryAddress;
    private Long expectedPointsCost;
    public String getDeliveryMethod(){return deliveryMethod;}
    public void setDeliveryMethod(String value){deliveryMethod=value;}
    public String getReceiverName(){return receiverName;}
    public void setReceiverName(String value){receiverName=value;}
    public String getReceiverPhone(){return receiverPhone;}
    public void setReceiverPhone(String value){receiverPhone=value;}
    public String getDeliveryAddress(){return deliveryAddress;}
    public void setDeliveryAddress(String value){deliveryAddress=value;}
    public Long getExpectedPointsCost(){return expectedPointsCost;}
    public void setExpectedPointsCost(Long value){expectedPointsCost=value;}
}
