package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.StudentRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.StudentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.vayurathaEcom.vayuecom.DTO.request.StudentSearchRequest;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.Student;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/students")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class StudentController {

    private final StudentService studentService;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody StudentRequestDTO dto) {
        return ResponseEntity.ok(studentService.createStudent(dto));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importFile(@RequestParam("file") MultipartFile file) {
        ImportResult<Student> result = studentService.importStudents(file);

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message(String.format(
                                "Import done. Success: %d, Failed: %d",
                                result.getSuccessCount(),
                                result.getFailedCount()))
                        .data(result)
                        .build());
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate() {
        String header = "FullName,Email,Mobile,EmergencyContact,Address,CourseId,Notes\n";
        String sample = "Karthik Raj,karthik.raj@example.com,9876543210,9123456780,\"12 MG Road, Chennai\",15,\"Interested in weekend batch\"\n";

        byte[] content = (header + sample).getBytes(java.nio.charset.StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=student_import_template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(content);
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@RequestBody StudentSearchRequest request) {
        if (request.getExportType() == null) {
            return ResponseEntity.badRequest().build();
        }

        java.io.ByteArrayInputStream data = studentService.exportStudents(request);

        String filename = "students_report." + switch (request.getExportType()) {
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
            case CSV -> "csv";
        };
        String contentType = switch (request.getExportType()) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
        headers.add(HttpHeaders.CONTENT_TYPE, contentType);

        try {
            return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Students could not be exported. Please try again", e);
        }
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<?>> search(@RequestBody StudentSearchRequest request) {
        return ResponseEntity.ok(studentService.getStudentsFiltered(request));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(studentService.getAllStudents());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(studentService.getStudentById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @Valid @RequestBody StudentRequestDTO dto) {
        return ResponseEntity.ok(studentService.updateStudent(id, dto));
    }

    @PatchMapping("/{id}/progress")
    public ResponseEntity<ApiResponseDto<?>> updateProgress(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Integer progress = body.get("progressPercent");
        if (progress == null) {
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("progressPercent is required in the request body")
                            .build());
        }
        return ResponseEntity.ok(studentService.updateProgress(id, progress));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(studentService.deleteStudent(id));
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchived() {
        return ResponseEntity.ok(studentService.getArchivedStudents());
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        return ResponseEntity.ok(studentService.restoreStudent(id));
    }

    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<ApiResponseDto<?>> permanentDelete(@PathVariable Long id) {
        return ResponseEntity.ok(studentService.permanentlyDeleteStudent(id));
    }
}