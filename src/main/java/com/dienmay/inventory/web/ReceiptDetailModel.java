package com.dienmay.inventory.web;

import com.dienmay.inventory.dto.ReceiptDetail;
import com.dienmay.inventory.dto.ReceiptReadiness;
import com.dienmay.inventory.service.GoodsReceiptEvidenceService.AttachmentView;
import com.dienmay.inventory.service.GoodsReceiptEvidenceService.SignatureView;
import java.util.List;
import java.util.UUID;
import org.springframework.ui.Model;

final class ReceiptDetailModel {
    private ReceiptDetailModel() {}

    static void populate(Model model, ReceiptDetail detail, List<AttachmentView> attachments, List<SignatureView> signatures) {
        var active = signatures.stream().filter(SignatureView::valid)
            .filter(s -> s.contentHash().equals(detail.contentHash())).toList();
        var readiness = ReceiptReadiness.of(attachments.size(), active.stream().map(SignatureView::signerRole).toList());
        model.addAttribute("detail", detail);
        model.addAttribute("completeToken", UUID.randomUUID().toString());
        model.addAttribute("attachments", attachments);
        model.addAttribute("signatures", signatures);
        model.addAttribute("readiness", readiness);
        model.addAttribute("delivererSig", active.stream().filter(s -> "DELIVERER".equals(s.signerRole())).findFirst().orElse(null));
        model.addAttribute("receiverSig", active.stream().filter(s -> "RECEIVER".equals(s.signerRole())).findFirst().orElse(null));
        model.addAttribute("resignDeliverer", !readiness.delivererSigned() && signatures.stream().anyMatch(s -> "DELIVERER".equals(s.signerRole())));
        model.addAttribute("resignReceiver", !readiness.receiverSigned() && signatures.stream().anyMatch(s -> "RECEIVER".equals(s.signerRole())));
    }
}
