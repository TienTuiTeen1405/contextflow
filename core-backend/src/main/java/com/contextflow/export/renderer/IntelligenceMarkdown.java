package com.contextflow.export.renderer;

import com.contextflow.export.dto.PersonalIntelligenceDocument;
import com.contextflow.export.dto.ProjectConfigurationDocument;
import com.contextflow.export.dto.RuleExport;
import com.contextflow.export.dto.SkillExport;
import java.util.List;

/** Layout of the Personal Intelligence and Project Configuration exports. */
final class IntelligenceMarkdown {
    private IntelligenceMarkdown() {}

    static void write(MarkdownBuilder md, PersonalIntelligenceDocument document) {
        md.heading(1, "Personal Intelligence");
        md.field("Thời điểm xuất", document.getExportedAt());
        md.field("Trạng thái", toggle(document.isPersonalIntelligenceEnabled()));
        md.heading(2, "Hồ sơ cá nhân");
        md.quote(document.getPersonalProfileText());
        md.heading(2, "Chỉ dẫn cá nhân");
        md.quote(document.getPersonalInstructions());
        writeSkills(md, "Kỹ năng cá nhân", document.getPersonalSkills());
    }

    static void write(MarkdownBuilder md, ProjectConfigurationDocument document) {
        md.heading(1, "Cấu hình dự án: " + document.getProject().getName());
        md.field("Thời điểm xuất", document.getExportedAt());
        md.field("Mô tả", document.getProject().getDescription());
        md.field("Project Intelligence", toggle(document.isProjectIntelligenceEnabled()));
        md.heading(2, "Thông tin dự án");
        md.quote(document.getProjectInformation());
        md.heading(2, "Quy tắc");
        for (RuleExport rule : document.getRules()) {
            md.heading(3, rule.getName());
            md.field("Mức áp dụng", rule.getEnforcementLevel());
            md.field("Độ ưu tiên", rule.getPriority());
            md.field("Trạng thái", toggle(rule.isEnabled()));
            md.quote(rule.getContent());
        }
        writeSkills(md, "Kỹ năng dự án", document.getSkills());
    }

    private static void writeSkills(MarkdownBuilder md, String title, List<SkillExport> skills) {
        md.heading(2, title);
        for (SkillExport skill : skills) {
            md.heading(3, skill.getName());
            md.field("Mô tả", skill.getDescription());
            md.field("Độ ưu tiên", skill.getPriority());
            md.field("Trạng thái", toggle(skill.isEnabled()));
            md.quote(skill.getContent());
        }
    }

    private static String toggle(boolean enabled) {
        return enabled ? "đang bật" : "đang tắt";
    }
}
