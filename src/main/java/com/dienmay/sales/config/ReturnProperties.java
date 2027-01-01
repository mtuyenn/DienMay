package com.dienmay.sales.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "app.returns")
public class ReturnProperties {
    private boolean cancelSameDayOnly = true;

    @Min(0) @Max(3650)
    private int returnWindowDays = 7;

    public boolean isCancelSameDayOnly() { return cancelSameDayOnly; }
    public void setCancelSameDayOnly(boolean value) { cancelSameDayOnly = value; }
    public int getReturnWindowDays() { return returnWindowDays; }
    public void setReturnWindowDays(int value) { returnWindowDays = value; }
}
