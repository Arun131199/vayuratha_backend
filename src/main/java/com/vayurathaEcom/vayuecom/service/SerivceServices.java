package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface SerivceServices {

    ApiResponseDto<?> createService(ServiceRequestDTO dto,MultipartFile serviceImage,List<MultipartFile> photos);
    ApiResponseDto<?> updateService(Long id,ServiceRequestDTO dto,MultipartFile newImage,List<MultipartFile> newPhotos);
    ApiResponseDto<?> deleteService(Long id);
    ApiResponseDto<?> getAllServices();
    ApiResponseDto<?> getServiceById(Long id);

    ApiResponseDto<?> searchServices(ServiceSearchRequest request);
    ByteArrayInputStream exportServices(ServiceSearchRequest request);
    ImportResult<ServiceEntity> importServices(MultipartFile file);

    ApiResponseDto<?> getServiceStats();

    ApiResponseDto<?> getArchivedServices();
    ApiResponseDto<?> restoreService(Long id);
    ApiResponseDto<?> permanentlyDeleteService(Long id);

}
