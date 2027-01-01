package com.dienmay.warranty;

import com.dienmay.inventory.service.PrivateEvidenceStorage;
import com.dienmay.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class WarrantyPrivateStorageTest {
    @TempDir Path temp;
    final byte[] png=new byte[]{(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a,0,0,0,0};
    PrivateEvidenceStorage storage(){return new PrivateEvidenceStorage(temp.resolve("private").toString(),temp.resolve("public").toString());}
    MockMultipartFile image(){return new MockMultipartFile("file","device.png","image/png",png);}
    @Test void store_whenWarrantyImage_writesOutsidePublicDirectory() throws Exception {
        var storage=storage();var result=storage.storeWarrantyImage(10L,image());
        assertThat(result.storageKey()).startsWith("warranty/10/").endsWith(".png");
        assertThat(storage.read(result.storageKey())).containsExactly(png);
        assertThat(Files.exists(temp.resolve("public"))).isFalse();
    }
    @Test void store_whenTransactionRollsBack_removesPrivateFile(){
        var storage=storage();TransactionSynchronizationManager.initSynchronization();
        try {
            var result=storage.storeWarrantyImage(10L,image());
            assertThat(Files.exists(storage.getRoot().resolve(result.storageKey()))).isTrue();
            TransactionSynchronizationManager.getSynchronizations().forEach(s->s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertThat(Files.exists(storage.getRoot().resolve(result.storageKey()))).isFalse();
        } finally {TransactionSynchronizationManager.clearSynchronization();}
    }
    @Test void store_whenPdfDisguisedAsImage_rejectsContent(){
        var storage=storage();var file=new MockMultipartFile("file","device.png","image/png","%PDF-1.7\ncontent".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertThatThrownBy(()->storage.storeWarrantyImage(10L,file)).isInstanceOf(BusinessException.class);
    }
    @Test void read_whenTraversalOrPublicUrl_rejectsKey(){
        var storage=storage();
        assertThatThrownBy(()->storage.read("warranty/10/../../secret.png")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(()->storage.read("/uploads/device.png")).isInstanceOf(BusinessException.class);
    }
}
