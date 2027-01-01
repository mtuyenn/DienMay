package com.dienmay.customer.auth;
import com.dienmay.customer.entity.Customer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.util.List;
public class CustomerUserDetails extends User {
    private final Long customerId;private final String fullName;
    // Giữ dấu vân tay của BCrypt string, không giữ password/hash sau eraseCredentials().
    // Khi DB đổi mật khẩu, mọi principal cũ không còn khớp ở request tiếp theo.
    private final byte[] credentialFingerprint;
    public CustomerUserDetails(Customer c){super(c.getEmail(),c.getPasswordHash(),c.isActive(),true,true,true,List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));customerId=c.getId();fullName=c.getFullName();credentialFingerprint=fingerprint(c.getPasswordHash());}
    public Long getCustomerId(){return customerId;}public String getFullName(){return fullName;}
    public boolean matchesPasswordHash(String hash){return hash!=null&&credentialFingerprint!=null&&java.security.MessageDigest.isEqual(credentialFingerprint,fingerprint(hash));}
    private static byte[] fingerprint(String hash){
        try{return java.security.MessageDigest.getInstance("SHA-256").digest(hash.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException("Thiếu SHA-256",impossible);}
    }
}
