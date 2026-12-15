package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.AdminMobileTestServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/mobile-tests")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminMobileTestController {

    private final AdminMobileTestServiceImpl service;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody ExamRequest request) {
        return respond(HttpStatus.CREATED, "Exam created", service.create(request));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return respond(HttpStatus.OK, "Exams fetched", service.list(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> get(@PathVariable Long id) {
        return respond(HttpStatus.OK, "Exam fetched", service.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @Valid @RequestBody ExamRequest request) {
        return respond(HttpStatus.OK, "Exam updated", service.update(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> changeStatus(@PathVariable Long id,
                                                          @Valid @RequestBody StatusRequest request) {
        return respond(HttpStatus.OK, "Exam status updated", service.changeStatus(id, request.status()));
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> archived(
            @PageableDefault(size = 100, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return respond(HttpStatus.OK, "Archived exams fetched", service.listArchived(pageable));
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        return respond(HttpStatus.OK, "Exam restored", service.restore(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> archive(@PathVariable Long id) {
        service.archive(id);
        return respond(HttpStatus.OK, "Exam archived", null);
    }

    @PostMapping("/{id}/questions/import")
    public ResponseEntity<ApiResponseDto<?>> importQuestions(@PathVariable Long id,
                                                             @RequestBody QuestionImportRequest request) {
        return respond(HttpStatus.OK, "Questions imported", service.importQuestions(id, request));
    }

    @GetMapping("/{id}/questions")
    public ResponseEntity<ApiResponseDto<?>> questions(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return respond(HttpStatus.OK, "Questions fetched", service.listQuestions(id, pageable));
    }

    @DeleteMapping("/{id}/questions/{questionId}")
    public ResponseEntity<ApiResponseDto<?>> deleteQuestion(@PathVariable Long id, @PathVariable Long questionId) {
        service.deleteQuestion(id, questionId);
        return respond(HttpStatus.OK, "Question deleted", null);
    }

    @GetMapping("/{id}/participants")
    public ResponseEntity<ApiResponseDto<?>> participants(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return respond(HttpStatus.OK, "Participants fetched", service.participants(id, status, pageable));
    }

    private ResponseEntity<ApiResponseDto<?>> respond(HttpStatus status, String message, Object data) {
        return ResponseEntity.status(status).body(ApiResponseDto.builder()
                .success(true)
                .statusCode(status.value())
                .message(message)
                .data(data)
                .build());
    }
}