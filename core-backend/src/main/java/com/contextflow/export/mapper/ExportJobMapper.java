package com.contextflow.export.mapper;

import com.contextflow.export.dto.ExportJobResponse;
import com.contextflow.export.dto.ExportStatus;
import com.contextflow.export.entity.ExportJob;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ExportJobMapper {
    @Mapping(target = "status", source = "currentStatus")
    @Mapping(target = "fileName", source = "fileName")
    ExportJobResponse toResponse(ExportJob job, ExportStatus currentStatus, String fileName);
}
