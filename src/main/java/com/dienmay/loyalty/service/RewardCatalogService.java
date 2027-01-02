package com.dienmay.loyalty.service;

import com.dienmay.catalog.service.FileStorageService;
import com.dienmay.common.exception.*;
import com.dienmay.loyalty.dto.RewardForm;
import com.dienmay.sales.security.*;
import jakarta.validation.Validator;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;

@Service @Transactional(readOnly=true)
public class RewardCatalogService {
    public record Editor(RewardForm form,String imageUrl,int stock) { }
    private final JdbcTemplate jdbc;private final SalesAccess access;private final FileStorageService storage;private final Validator validator;
    public RewardCatalogService(JdbcTemplate jdbc,SalesAccess access,FileStorageService storage,Validator validator){this.jdbc=jdbc;this.access=access;this.storage=storage;this.validator=validator;}
    public RewardForm newForm(SalesActor actor){access.requireAdmin(actor);return new RewardForm();}
    public Editor edit(long id,SalesActor actor){access.requireAdmin(actor);return load(id,false);}
    private Editor load(long id,boolean lock){
        var rows=jdbc.query("SELECT * FROM loyalty_reward WHERE id=?"+(lock?" FOR UPDATE":""),(rs,n)->{
            var form=new RewardForm();form.setName(rs.getString("name"));form.setDescription(rs.getString("description"));
            form.setPointsCost(rs.getLong("points_cost"));form.setReferenceValue(rs.getBigDecimal("reference_value").stripTrailingZeros());form.setActive(rs.getBoolean("active"));
            form.setRewardType(rs.getString("reward_type"));
            if(form.isVoucher()){form.setVoucherPercent(rs.getInt("voucher_percent"));form.setVoucherMinOrder(rs.getBigDecimal("voucher_min_order").stripTrailingZeros());form.setVoucherValidDays(rs.getInt("voucher_valid_days"));}
            return new Editor(form,rs.getString("image_url"),rs.getInt("stock"));
        },id);
        if(rows.isEmpty())throw new ResourceNotFoundException("Không tìm thấy quà tặng.");return rows.getFirst();
    }
    @Transactional
    public long create(RewardForm form,MultipartFile photo,SalesActor actor){
        access.requireAdmin(actor);validate(form);
        if(!form.isVoucher()&&(photo==null||photo.isEmpty()))throw new BusinessException("Vui lòng chọn ảnh quà tặng.");
        String code="GIFT_"+form.getSubmissionToken().replace("-","");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM loyalty_reward WHERE code=?",Long.class,code)>0)
            throw new BusinessException("Yêu cầu này đã được lưu. Vui lòng kiểm tra danh sách quà.");
        String image=photo!=null&&!photo.isEmpty()?store(photo):null;
        try{jdbc.update("INSERT INTO loyalty_reward(code,name,description,icon,points_cost,reference_value,stock,active,image_url,reward_type,voucher_percent,voucher_min_order,voucher_valid_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                code,form.getName().strip(),form.getDescription().strip(),form.isVoucher()?"confirmation_number":"redeem",form.getPointsCost(),form.getReferenceValue(),form.getInitialStock(),form.isActive(),image,
                form.getRewardType(),form.isVoucher()?form.getVoucherPercent():null,form.isVoucher()?form.getVoucherMinOrder():null,form.isVoucher()?form.getVoucherValidDays():null);}
        catch(DuplicateKeyException error){throw new BusinessException("Yêu cầu này đã được lưu. Vui lòng kiểm tra danh sách quà.");}
        return jdbc.queryForObject("SELECT id FROM loyalty_reward WHERE code=?",Long.class,code);
    }
    @Transactional
    public void update(long id,RewardForm form,MultipartFile photo,SalesActor actor){
        access.requireAdmin(actor);validate(form);var previous=load(id,true);
        if(!previous.form().getRewardType().equals(form.getRewardType()))throw new BusinessException("Không đổi loại quà đã tạo. Hãy tạo một quà mới nếu cần loại khác.");
        String image=photo!=null&&!photo.isEmpty()?store(photo):previous.imageUrl();
        if(!form.isVoucher()&&(image==null||image.isBlank()))throw new BusinessException("Vui lòng chọn ảnh quà tặng.");
        // Không ghi stock từ form sửa: lượt đổi và bổ sung tồn có thể đang chạy đồng thời.
        jdbc.update("UPDATE loyalty_reward SET name=?,description=?,points_cost=?,reference_value=?,active=?,image_url=?,voucher_percent=?,voucher_min_order=?,voucher_valid_days=? WHERE id=?",
                form.getName().strip(),form.getDescription().strip(),form.getPointsCost(),form.getReferenceValue(),form.isActive(),image,
                form.isVoucher()?form.getVoucherPercent():null,form.isVoucher()?form.getVoucherMinOrder():null,form.isVoucher()?form.getVoucherValidDays():null,id);
        // Không sửa snapshot tên/điểm trên các lượt đổi đã tạo; giữ ảnh cũ để tránh mất liên kết đang dùng.
    }
    @Transactional
    public void visibility(long id,boolean active,SalesActor actor){access.requireAdmin(actor);load(id,true);jdbc.update("UPDATE loyalty_reward SET active=? WHERE id=?",active,id);}
    private void validate(RewardForm form){
        if(form==null)throw new BusinessException("Thông tin quà tặng không hợp lệ.");
        var errors=validator.validate(form);
        if(!errors.isEmpty())throw new BusinessException(errors.stream().map(v->v.getMessage()).sorted().findFirst().orElseThrow());
    }
    private String store(MultipartFile photo){
        String url=storage.store(photo);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            @Override public void afterCompletion(int status){if(status!=STATUS_COMMITTED)try{storage.delete(url);}catch(RuntimeException error){org.slf4j.LoggerFactory.getLogger(RewardCatalogService.class).error("Không thể dọn ảnh quà {} sau rollback",url,error);}}
        });return url;
    }
}
