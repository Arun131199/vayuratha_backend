package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.service.RpcService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;


@RestController
@RequestMapping("/api/v1/rpce-enroll")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class RpcController {
    private final RpcService service;
    private final FileExportImportService fileService;
    private final com.vayurathaEcom.vayuecom.service.rpto.RptoService rptoService;
    private final com.vayurathaEcom.vayuecom.service.RpcFileService files;


    @PostMapping(
            value = "/enroll",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponseDto<?>> enrollWithDocuments(
            @Valid @ModelAttribute RpcRequestDTO request,
            @RequestPart(value = "tenthMarksheet", required = false)
            MultipartFile tenthMarksheet,
            @RequestPart(value = "aadhaarCard", required = false)
            MultipartFile aadhaarCard,
            @RequestPart(value = "passport", required = false)
            MultipartFile passport,
            // papers left out are taken from this earlier application of the same customer
            @RequestParam(required = false) String savedFrom
    ) {

        ApiResponseDto<?> res = service.enrollWithDocuments(
                        request,
                        tenthMarksheet,
                        aadhaarCard,
                        passport,
                        savedFrom
                );
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/{enrollmentId}/payment/create")
    public ResponseEntity<ApiResponseDto<?>> createPaymentOrder(@PathVariable String enrollmentId,
                                                                @RequestParam(defaultValue = "FULL") String option,
                                                                @RequestParam(required = false) String couponCode,
                                                                @RequestParam(required = false) Long addOnSlotId,
                                                                @RequestParam(required = false) Long comboId,
                                                                // the RPC course being booked: it can have its own initial amount
                                                                @RequestParam(required = false) Long courseId) {
        ApiResponseDto<?> response = service.createPaymentOrder(enrollmentId, option, couponCode, addOnSlotId, comboId, courseId);
        return ResponseEntity
                .status(response.getStatusCode())
                .body(response);
    }

    @PostMapping("/payment/verify")
    public ResponseEntity<ApiResponseDto<?>> verifyPayment(@RequestBody @Valid RpcPaymentVerifyRequest request) {
        ApiResponseDto<?> response = service.verifyPayment(request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/slots")
    public ResponseEntity<ApiResponseDto<?>> getAvailableSlots(@RequestParam(required = false) Long rptoId) {
        ApiResponseDto<?> response = service.getAvailableSlots(rptoId);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/rptos")
    public ResponseEntity<ApiResponseDto<?>> getRptos() {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200)
                .message("RPTOs").data(rptoService.activeRptos()).build());
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponseDto<?>> getMyBookings() {
        ApiResponseDto<?> response = service.getMyBookings();
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    /** The papers this customer uploaded for RPC, and the RPC certificate when staff have added it. */
    @GetMapping("/my/documents")
    public ResponseEntity<ApiResponseDto<?>> getMyDocuments() {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200)
                .message("My documents").data(files.mine()).build());
    }

    @GetMapping("/my/documents/{enrollmentId}/{type}")
    public ResponseEntity<byte[]> openMyDocument(@PathVariable String enrollmentId, @PathVariable String type) {
        return file(files.openMine(enrollmentId, type));
    }

    @PostMapping(value = "/{id}/certificate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> addCertificate(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        files.addCertificate(id, file);
        return ResponseEntity.ok(service.getEnrollmentById(id));
    }

    @DeleteMapping("/{id}/certificate")
    public ResponseEntity<ApiResponseDto<?>> removeCertificate(@PathVariable Long id) {
        files.removeCertificate(id);
        return ResponseEntity.ok(service.getEnrollmentById(id));
    }

    private static ResponseEntity<byte[]> file(byte[] data) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(com.vayurathaEcom.vayuecom.service.RpcFileService.typeOf(data)))
                .cacheControl(CacheControl.noStore()).body(data);
    }

    @PostMapping("/{enrollmentId}/slot")
    public ResponseEntity<ApiResponseDto<?>> selectSlot(
            @PathVariable String enrollmentId,
            @RequestBody @Valid RpcSlotSelectionRequest request) {
        ApiResponseDto<?> response = service.selectSlot(enrollmentId, request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getUser(){
        return ResponseEntity.status(HttpStatus.OK).body(service.getAllEnrollments());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {
        ApiResponseDto<?> response = service.getEnrollmentById(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{id}/documents/{type}")
    public ResponseEntity<?> viewDocument(@PathVariable Long id, @PathVariable String type) {
        byte[] data = service.getDocument(id, type);
        if (data == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("This document is no longer available")
                    .build());
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .body(data);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateStatus(@PathVariable Long id, @RequestBody @Valid UpdateEnrollmentStatusRequest request){
        ApiResponseDto<?> response=service.updateEnrollmentStatus(id,request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<?>> filter(
            @RequestBody EnrollmentSearchRequest request){

        ApiResponseDto<?> response =
                service.searchEnrollments(request);

        return ResponseEntity
                .status(response.getStatusCode())
                .body(response);
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestBody EnrollmentSearchRequest request) {

        ByteArrayInputStream data =
                service.exportEnrollments(request);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" +
                        fileService.getFilename(
                                request.getExportType(),
                                "rpc_enrollments"));
        headers.add(HttpHeaders.CONTENT_TYPE,
                fileService.getContentType(
                        request.getExportType()));

        return ResponseEntity.ok()
                .headers(headers)
                .body(data.readAllBytes());
    }


    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importFile(@RequestParam("file") MultipartFile file){
        ImportResult<RpcEnroll> result =
                service.importEnrollments(file);

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message(String.format(
                                "Import done. " +
                                        "Success: %d, Failed: %d",
                                result.getSuccessCount(),
                                result.getFailedCount()))
                        .data(result)
                        .build());
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate(@RequestParam(defaultValue = "csv") String type) {
        byte[] content;
        String filename;
        String contentType;

        String header="Username,Email,Mobile,Age,Gender," +
                "Address,City,State,PostalCode,Country\n";
        String sample = "John Doe,john@example.com," +
                "9876543210,25,Male," +
                "123 Main St,Chennai," +
                "Tamil Nadu,600001,India\n";

        if ("excel".equalsIgnoreCase(type)) {
            content = buildExcelTemplate();
            filename = "rpc_import_template.xlsx";
            contentType = "application/vnd.openxmlformats-" +
                    "officedocument.spreadsheetml.sheet";
        } else {
            content = (header + sample)
                    .getBytes(StandardCharsets.UTF_8);
            filename = "rpc_import_template.csv";
            contentType = "text/csv";
        }

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" + filename);

        headers.add(HttpHeaders.CONTENT_TYPE, contentType);

        return ResponseEntity.ok()
                .headers(headers)
                .body(content);
    }

    @PatchMapping("/{id}/assign")
    public ResponseEntity<ApiResponseDto<?>> assignLead(
            @PathVariable Long id,
            @RequestBody @jakarta.validation.Valid com.vayurathaEcom.vayuecom.DTO.request.AssignLeadRequest request) {
        ApiResponseDto<?> response = service.assignLead(id, request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/{id}/remarks")
    public ResponseEntity<ApiResponseDto<?>> addRemark(
            @PathVariable Long id,
            @RequestBody @jakarta.validation.Valid com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest request,
            org.springframework.security.core.Authentication authentication) {
        ApiResponseDto<?> response = service.addRemark(id, request, authentication.getName());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{id}/remarks")
    public ResponseEntity<ApiResponseDto<?>> getRemarks(@PathVariable Long id) {
        ApiResponseDto<?> response = service.getRemarks(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/my-leads")
    public ResponseEntity<ApiResponseDto<?>> getMyAssignedLeads(org.springframework.security.core.Authentication authentication) {
        ApiResponseDto<?> response = service.getMyAssignedLeads(authentication.getName());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }



    private byte[] buildExcelTemplate() {
        try(
                Workbook wb=new XSSFWorkbook();
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                ){
            Sheet sheet=wb.createSheet("RPC Import Template");
            CellStyle style = wb.createCellStyle();
            style.setFillForegroundColor(
                    IndexedColors.DARK_BLUE.getIndex());
            style.setFillPattern(
                    FillPatternType.SOLID_FOREGROUND);

            Font font = wb.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);

            String[] headers = {
                    "Username", "Email", "Mobile", "Age",
                    "Gender", "Address", "City", "State",
                    "PostalCode", "Country"
            };

            Row headerRow  = sheet.createRow(0);
            for(int i=0;i<headers.length;i++){
                Cell cell=headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(style);
                sheet.autoSizeColumn(i);
            }

            Row sampleRow = sheet.createRow(1);
            Object[] sample = {
                    "John Doe", "john@example.com",
                    "9876543210", 25, "Male",
                    "123 Main St", "Chennai",
                    "Tamil Nadu", "600001", "India"
            };

            for(int i=0;i<sample.length;i++){
                Cell cell = sampleRow.createCell(i);
                if (sample[i] instanceof Integer num) {
                    cell.setCellValue(num);
                } else {
                    cell.setCellValue(sample[i].toString());
                }
            }

            wb.write(out);
            return out.toByteArray();
        }catch (IOException e) {
            throw new RuntimeException(
                    "Template generation failed");
        }
    }

}
