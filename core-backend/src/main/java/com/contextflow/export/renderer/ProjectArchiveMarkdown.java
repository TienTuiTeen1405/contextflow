package com.contextflow.export.renderer;

import com.contextflow.export.dto.KnowledgeItemExport;
import com.contextflow.export.dto.ProjectArchiveDocument;
import com.contextflow.export.dto.SotDecisionExport;
import com.contextflow.export.dto.SotEvidenceExport;
import com.contextflow.export.dto.TombstoneExport;

/** Project Archive layout: Knowledge Base and Source of Truth are two separate sections. */
final class ProjectArchiveMarkdown {
    private ProjectArchiveMarkdown() {}

    static void write(MarkdownBuilder md, ProjectArchiveDocument archive) {
        md.heading(1, "Lưu trữ dự án: " + archive.getProject().getName());
        md.field("Thời điểm xuất", archive.getExportedAt());
        md.field("Mô tả", archive.getProject().getDescription());

        md.heading(2, "Project Knowledge Base");
        if (archive.getKnowledgeBase().isEmpty()) {
            md.paragraph("Chưa có mục tri thức nào.");
        }
        archive.getKnowledgeBase().forEach(item -> writeKnowledgeItem(md, item));

        md.heading(2, "Source of Truth");
        if (archive.getSourceOfTruth().isEmpty()) {
            md.paragraph("Chưa có quyết định nào.");
        }
        archive.getSourceOfTruth().forEach(decision -> writeDecision(md, decision));
    }

    private static void writeKnowledgeItem(MarkdownBuilder md, KnowledgeItemExport item) {
        md.heading(3, item.getTitle() == null ? item.getItemType() : item.getTitle());
        md.field("ID", item.getId());
        md.field("Loại", item.getItemType());
        md.field("Trạng thái", item.getStatus());
        md.field("Nguồn", source(item.getSourceLinkStatus(), item.getSourceTombstone()));
        md.field("Tạo lúc", item.getCreatedAt());
        md.field("Cập nhật lúc", item.getUpdatedAt());
        md.quote(item.getContent());
    }

    private static void writeDecision(MarkdownBuilder md, SotDecisionExport decision) {
        boolean current = "ACTIVE".equals(decision.getStatus());
        md.heading(3, (current ? "[Hiện hành] " : "[Đã thay thế] ") + decision.getTitle());
        md.field("ID", decision.getId());
        md.field("Phạm vi", decision.getScopeDescription());
        md.field("Xác nhận lúc", decision.getConfirmedAt());
        md.field("Thay thế cho", decision.getSupersedesDecisionId());
        md.field("Được thay thế bởi", decision.getSupersededByDecisionId());
        for (SotEvidenceExport evidence : decision.getEvidences()) {
            String label =
                    evidence.getDisplayLabel() == null
                            ? evidence.getEvidenceKind()
                            : evidence.getDisplayLabel();
            md.field("Căn cứ", label + " — " + source(evidence.getEvidenceStatus(), null));
        }
        md.quote(decision.getDecisionContent());
        if (decision.getRationale() != null && !decision.getRationale().isBlank()) {
            md.paragraph("**Lý do:**");
            md.quote(decision.getRationale());
        }
    }

    /** Describes whether a source can still be opened, naming it when it was deleted. */
    static String source(String linkStatus, TombstoneExport tombstone) {
        if ("AVAILABLE".equals(linkStatus)) {
            return "còn truy cập được";
        }
        return tombstone == null
                ? "⚠ nguồn không còn khả dụng (UNAVAILABLE)"
                : "⚠ nguồn \"" + tombstone.getDisplayLabel() + "\" đã bị xóa (UNAVAILABLE)";
    }
}
