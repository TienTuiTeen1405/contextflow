package com.contextflow.conversation.mapper;

import com.contextflow.conversation.dto.ChapterOutlineItem;
import com.contextflow.conversation.dto.ChapterView;
import com.contextflow.conversation.entity.Chapter;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ChapterMapper {
    ChapterView toView(Chapter chapter);

    ChapterOutlineItem toOutline(Chapter chapter);
}
