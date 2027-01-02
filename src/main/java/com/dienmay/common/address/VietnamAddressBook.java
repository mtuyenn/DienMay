package com.dienmay.common.address;

import com.dienmay.common.exception.BusinessException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;

public final class VietnamAddressBook {
    public record Ward(String code,String name) { }
    public record Province(String code,String name,List<Ward> wards) {
        public Province { wards=List.copyOf(wards); }
    }
    private VietnamAddressBook() { }
    private static final class Catalog {
        private static final List<Province> PROVINCES=load();
        private static final Map<String,Province> BY_CODE=index(PROVINCES);
    }

    public static List<Province> provinces(){return Catalog.PROVINCES;}

    public static String resolve(AddressFields form,String previousAddress,boolean required){
        String provinceCode=clean(form.getProvinceCode()),wardCode=clean(form.getWardCode()),street=clean(form.getStreetAddress());
        boolean hasParts=provinceCode!=null||wardCode!=null||street!=null;
        // Giữ dữ liệu lịch sử/API cũ khi chưa dùng các trường địa chỉ mới.
        if(!form.isStructuredAddress()&&!hasParts){
            String legacy=clean(previousAddress);
            if(required&&legacy==null)throw new BusinessException("Vui lòng nhập địa chỉ nhận hàng.");
            return legacy;
        }
        if(!required&&!hasParts)return null;
        Province province=Catalog.BY_CODE.get(provinceCode);
        if(province==null)throw new BusinessException("Vui lòng chọn tỉnh/thành phố hợp lệ.");
        Ward ward=province.wards().stream().filter(w->w.code().equals(wardCode)).findFirst()
                .orElseThrow(()->new BusinessException("Vui lòng chọn phường/xã thuộc tỉnh/thành phố đã chọn."));
        if(street==null||street.length()<2||street.length()>180)
            throw new BusinessException("Vui lòng nhập số nhà, tên đường/thôn ấp từ 2 đến 180 ký tự.");
        String full=street+", "+ward.name()+", "+province.name();
        if(full.length()>255)throw new BusinessException("Địa chỉ đầy đủ tối đa 255 ký tự. Vui lòng rút gọn số nhà, tên đường.");
        form.setProvinceCode(province.code());form.setWardCode(ward.code());form.setStreetAddress(street);
        return full;
    }
    private static String clean(String value){return value==null||value.isBlank()?null:value.strip();}
    private static List<Province> load(){
        try(var stream=VietnamAddressBook.class.getResourceAsStream("/static/js/data/vietnam-addresses.json")){
            if(stream==null)throw new IllegalStateException("Thiếu danh mục địa chỉ Việt Nam.");
            List<Province> provinces=new ObjectMapper().readValue(stream,new TypeReference<>(){});
            Set<String> wardCodes=new HashSet<>();
            for(var province:provinces)for(var ward:province.wards()){
                if(!wardCodes.add(ward.code()))throw new IllegalStateException("Mã phường/xã bị trùng: "+ward.code());
            }
            return List.copyOf(provinces);
        }catch(IOException error){throw new IllegalStateException("Không đọc được danh mục địa chỉ Việt Nam.",error);}
    }
    private static Map<String,Province> index(List<Province> provinces){
        Map<String,Province> result=new HashMap<>();
        for(var province:provinces)if(result.putIfAbsent(province.code(),province)!=null)throw new IllegalStateException("Mã tỉnh bị trùng.");
        return Collections.unmodifiableMap(result);
    }
}
