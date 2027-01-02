package com.dienmay.customer;

import com.dienmay.common.address.AddressFields;
import com.dienmay.common.address.VietnamAddressBook;
import com.dienmay.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class VietnamAddressBookTest {
    @Test void catalogHasThirtyFourProvincesAndAllWardsHaveUniqueCodes(){
        var provinces=VietnamAddressBook.provinces();assertThat(provinces).hasSize(34);
        var wards=provinces.stream().flatMap(p->p.wards().stream()).toList();assertThat(wards).hasSize(3321);
        assertThat(wards.stream().map(VietnamAddressBook.Ward::code)).doesNotHaveDuplicates();
        assertThat(provinces.stream().map(VietnamAddressBook.Province::code)).doesNotHaveDuplicates();
    }
    private AddressFields address(){
        var form=new AddressFields();form.setStructuredAddress(true);form.setProvinceCode("01");form.setWardCode("00004");form.setStreetAddress(" 12 Nguyễn Tri Phương ");return form;
    }
    @Test void canonicalAddressUsesVerifiedProvinceAndWardNamesInsteadOfPostedFullText(){
        assertThat(VietnamAddressBook.resolve(address(),"Địa chỉ bị sửa từ trình duyệt",true))
                .isEqualTo("12 Nguyễn Tri Phương, Phường Ba Đình, Thành phố Hà Nội");
    }
    @Test void wardFromAnotherProvinceAndUnknownCodesAreRejected(){
        var mismatch=address();mismatch.setProvinceCode("79");
        assertThatThrownBy(()->VietnamAddressBook.resolve(mismatch,null,true)).isInstanceOf(BusinessException.class).hasMessageContaining("phường/xã");
        var unknown=address();unknown.setProvinceCode("999");
        assertThatThrownBy(()->VietnamAddressBook.resolve(unknown,null,true)).hasMessageContaining("tỉnh/thành phố");
    }
    @Test void requiredStructuredAddressCannotFallBackToOldTextWhenSelectionsAreMissing(){
        var missing=new AddressFields();missing.setStructuredAddress(true);
        assertThatThrownBy(()->VietnamAddressBook.resolve(missing,"Địa chỉ cũ có sẵn",true)).hasMessageContaining("tỉnh/thành phố");
        var noStreet=address();noStreet.setStreetAddress(" ");
        assertThatThrownBy(()->VietnamAddressBook.resolve(noStreet,null,true)).hasMessageContaining("số nhà");
        var tooLong=address();tooLong.setStreetAddress("x".repeat(181));
        assertThatThrownBy(()->VietnamAddressBook.resolve(tooLong,null,true)).isInstanceOf(BusinessException.class);
    }
    @Test void untouchedHistoricalProfileAddressIsPreservedButExplicitClearRemovesIt(){
        var form=new AddressFields();assertThat(VietnamAddressBook.resolve(form," 123 địa chỉ cũ ",false)).isEqualTo("123 địa chỉ cũ");
        form.setStructuredAddress(true);assertThat(VietnamAddressBook.resolve(form,"123 địa chỉ cũ",false)).isNull();
    }
}
