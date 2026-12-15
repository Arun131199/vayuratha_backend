package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.StudentRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.StudentResponse;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enitity.Student;
import com.vayurathaEcom.vayuecom.enums.StudentStatus;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.repository.StudentRepository;
import com.vayurathaEcom.vayuecom.service.StudentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vayurathaEcom.vayuecom.DTO.request.StudentSearchRequest;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.web.multipart.MultipartFile;

import com.vayurathaEcom.vayuecom.component.CertificateGenerator;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class StudentServiceImpl implements StudentService {

    private final StudentRepository studentRepo;
    private final CoursesRepository courseRepo;
    private final FileExportImportService fileService;
    private final CloudinaryService cloudinaryService;
    private final CertificateGenerator certificateGenerator;

    @Override
    @Transactional
    public ApiResponseDto<?> createStudent(StudentRequestDTO dto) {
        if (studentRepo.existsByEmail(dto.getEmail())) {
            return error(409, "A student with this email already exists");
        }

        CoursesEntity course = courseRepo.findById(dto.getCourseId()).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }

        String studentId = generateStudentId();

        Student student = Student.builder()
                .studentId(studentId)
                .fullName(dto.getFullName())
                .email(dto.getEmail())
                .mobile(dto.getMobile())
                .emergencyContact(dto.getEmergencyContact())
                .address(dto.getAddress())
                .notes(dto.getNotes())
                .course(course)
                .progressPercent(0)
                .build();

        Student saved = studentRepo.save(student);
        log.info("Student created: {}", studentId);

        return success(201, "Student added successfully", toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateStudent(Long id, StudentRequestDTO dto) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }

        CoursesEntity course = courseRepo.findById(dto.getCourseId()).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }

        student.setFullName(dto.getFullName());
        student.setEmail(dto.getEmail());
        student.setMobile(dto.getMobile());
        student.setEmergencyContact(dto.getEmergencyContact());
        student.setAddress(dto.getAddress());
        student.setNotes(dto.getNotes());
        student.setCourse(course);

        if (dto.getStatus() != null) {
            student.setStatus(dto.getStatus());
        }

        studentRepo.save(student);
        log.info("Student updated: {}", student.getStudentId());

        return success(200, "Student updated successfully", toResponse(student));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProgress(Long id, Integer progressPercent) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }

        int oldProgress = student.getProgressPercent();
        student.setProgressPercent(progressPercent);

        if (progressPercent == 100 && oldProgress < 100) {
            student.setStatus(StudentStatus.COMPLETED);
            LocalDateTime completedAt = LocalDateTime.now();
            student.setCompletedAt(completedAt);

            byte[] pdfBytes = certificateGenerator.generate(
                    student.getFullName(),
                    student.getCourse() != null ? student.getCourse().getCourseName() : "Course",
                    student.getStudentId(),
                    completedAt
            );

            String courseCodeSuffix = student.getCourse() != null ? student.getCourse().getCourseCode() : "GEN";
            String publicId = student.getStudentId() + "_" + courseCodeSuffix + ".pdf";
            String certUrl = cloudinaryService.uploadBytes(pdfBytes, "certificates", publicId);
            student.setCertificateUrl(certUrl);

            log.info("Certificate generated and uploaded for student: {}", student.getStudentId());
        } else if (progressPercent > 0) {
            student.setStatus(StudentStatus.IN_PROGRESS);
        }

        studentRepo.save(student);
        return success(200, "Progress updated to " + progressPercent + "%", toResponse(student));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteStudent(Long id) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }
        student.setArchived(true);
        studentRepo.save(student);
        log.info("Student archived: {}", student.getStudentId());
        return success(200, "Student '" + student.getFullName() + "' archived successfully", null);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreStudent(Long id) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }
        student.setArchived(false);
        studentRepo.save(student);
        log.info("Student restored: {}", student.getStudentId());
        return success(200, "Student '" + student.getFullName() + "' restored successfully", toResponse(student));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> permanentlyDeleteStudent(Long id) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }
        String name = student.getFullName();
        studentRepo.delete(student);
        log.info("Student permanently deleted: {}", id);
        return success(200, "Student '" + name + "' permanently deleted", null);
    }

    @Override
    public ApiResponseDto<?> getArchivedStudents() {
        List<Student> students = studentRepo.findByArchivedTrue();
        return success(200, "Archived students: " + students.size(),
                students.stream().map(this::toResponse).toList());
    }

    @Override
    public ApiResponseDto<?> getAllStudents() {
        List<Student> students = studentRepo.findByArchivedFalse().stream()
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .toList();
        return success(200, "Students fetched: " + students.size(),
                students.stream().map(this::toResponse).toList());
    }

    @Override
    public ApiResponseDto<?> getStudentById(Long id) {
        Student student = studentRepo.findById(id).orElse(null);
        if (student == null) {
            return error(404, "Student not found");
        }
        return success(200, "Student found", toResponse(student));
    }

    @Override
    public ImportResult<Student> importStudents(MultipartFile file) {

        GenericImporter.RowMapper<Student> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public Student mapExcelRow(Row row, int rowNum) throws Exception {
                return parseStudentRow(rowNum,
                        getCellStr(row, 0), // Full Name
                        getCellStr(row, 1), // Email
                        getCellStr(row, 2), // Mobile
                        getCellStr(row, 3), // Emergency Contact
                        getCellStr(row, 4), // Address
                        getCellStr(row, 5), // Course ID
                        getCellStr(row, 6)  // Notes
                );
            }

            @Override
            public Student mapCsvRow(String[] cols, int rowNum) throws Exception {
                return parseStudentRow(rowNum,
                        getCol(cols, 0),
                        getCol(cols, 1),
                        getCol(cols, 2),
                        getCol(cols, 3),
                        getCol(cols, 4),
                        getCol(cols, 5),
                        getCol(cols, 6)
                );
            }

            private String getCol(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<Student> checker = (item, existing) -> {
            if (studentRepo.existsByEmail(item.getEmail())) {
                return "Email already exists in DB: " + item.getEmail();
            }
            for (Student s : existing) {
                if (s.getEmail().equalsIgnoreCase(item.getEmail())) {
                    return "Duplicate email in file: " + item.getEmail();
                }
            }
            return null;
        };

        ImportResult<Student> result = fileService.importFile(file, mapper, checker);

        if (!result.getSuccessItems().isEmpty()) {
            java.util.Set<String> usedIds = new java.util.HashSet<>();
            List<Student> withIds = result.getSuccessItems().stream()
                    .map(s -> {
                        String newId = generateStudentId(usedIds);
                        usedIds.add(newId);
                        s.setStudentId(newId);
                        return s;
                    })
                    .toList();
            studentRepo.saveAll(withIds);
            log.info("Imported {} students", result.getSuccessCount());
        }

        return result;
    }

    private Student parseStudentRow(int rowNum, String fullName, String email, String mobile,
                                    String emergencyContact, String address, String courseIdStr, String notes) {

        if (fullName == null || fullName.isBlank()) {
            throw new RuntimeException("Full Name is required");
        }
        if (email == null || email.isBlank()) {
            throw new RuntimeException("Email is required");
        }
        if (mobile == null || mobile.isBlank()) {
            throw new RuntimeException("Mobile is required");
        }
        if (courseIdStr == null || courseIdStr.isBlank()) {
            throw new RuntimeException("Course ID is required");
        }

        Long courseId;
        try {
            courseId = Long.parseLong(courseIdStr.trim());
        } catch (NumberFormatException e) {
            throw new RuntimeException("Invalid Course ID: " + courseIdStr);
        }

        CoursesEntity course = courseRepo.findById(courseId).orElse(null);
        if (course == null) {
            throw new RuntimeException("Course not found for ID: " + courseId);
        }

        return Student.builder()
                .fullName(fullName)
                .email(email)
                .mobile(mobile)
                .emergencyContact(emergencyContact)
                .address(address)
                .notes(notes)
                .course(course)
                .progressPercent(0)
                .status(StudentStatus.ENROLLED)
                .build();
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default -> "";
        };
    }

    @Override
    public ByteArrayInputStream exportStudents(StudentSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException("Export type is required please select one (Excel,Pdf,Csv)");
        }

        List<Student> data = request.getStudentIds() != null && !request.getStudentIds().isEmpty()
                ? studentRepo.findByStudentIdIn(request.getStudentIds()).stream()
                        .sorted(java.util.Comparator.comparing(Student::getId))
                        .toList()
                : filterStudents(request);

        if (data.isEmpty()) {
            throw new RuntimeException("No student found to export");
        }

        log.info("Exporting {} students", data.size());

        return fileService.export(
                data,
                request.getExportType(),
                "Vayuratha Private Limited",
                "Student Report",
                Student.class
        );
    }

    @Override
    public ApiResponseDto<?> getStudentsFiltered(StudentSearchRequest request) {
        List<Student> students = filterStudents(request);
        return success(200, "Students fetched: " + students.size(),
                students.stream().map(this::toResponse).toList());
    }

    private List<Student> filterStudents(StudentSearchRequest request) {
        List<Student> students = studentRepo.findByArchivedFalse().stream()
                .sorted(java.util.Comparator.comparing(Student::getId))
                .toList();

        if (request.getSearch() != null && !request.getSearch().isBlank()) {
            String needle = request.getSearch().toLowerCase();
            students = students.stream()
                    .filter(s -> s.getFullName().toLowerCase().contains(needle)
                            || s.getEmail().toLowerCase().contains(needle)
                            || s.getStudentId().toLowerCase().contains(needle))
                    .toList();
        }

        if (request.getDateFrom() != null && !request.getDateFrom().isBlank()) {
            LocalDate from = LocalDate.parse(request.getDateFrom());
            students = students.stream()
                    .filter(s -> !s.getEnrolledAt().toLocalDate().isBefore(from))
                    .toList();
        }

        if (request.getDateTo() != null && !request.getDateTo().isBlank()) {
            LocalDate to = LocalDate.parse(request.getDateTo());
            students = students.stream()
                    .filter(s -> !s.getEnrolledAt().toLocalDate().isAfter(to))
                    .toList();
        }

        return students;
    }


    private String generateStudentId() {
        return generateStudentId(java.util.Set.of());
    }

    private String generateStudentId(java.util.Set<String> excludeIds) {
        long count = studentRepo.count() + 1;
        String candidate;
        do {
            candidate = String.format("STU%03d", count);
            count++;
        } while (studentRepo.existsByStudentId(candidate) || excludeIds.contains(candidate));
        return candidate;
    }

    private StudentResponse toResponse(Student s) {
        return StudentResponse.builder()
                .id(s.getId())
                .studentId(s.getStudentId())
                .fullName(s.getFullName())
                .email(s.getEmail())
                .mobile(s.getMobile())
                .emergencyContact(s.getEmergencyContact())
                .address(s.getAddress())
                .notes(s.getNotes())
                .courseId(s.getCourse() != null ? s.getCourse().getId() : null)
                .courseName(s.getCourse() != null ? s.getCourse().getCourseName() : "RPC")
                .courseImage(s.getCourse() != null ? s.getCourse().getCourseImage() : null)
                .progressPercent(s.getProgressPercent())
                .certificateUrl(s.getCertificateUrl())
                .status(s.getStatus())
                .completedAt(s.getCompletedAt())
                .enrolledAt(s.getEnrolledAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private ApiResponseDto<?> success(int code, String msg, Object data) {
        return ApiResponseDto.builder().success(true).statusCode(code).message(msg).data(data).build();
    }

    private ApiResponseDto<?> error(int code, String msg) {
        return ApiResponseDto.builder().success(false).statusCode(code).message(msg).build();
    }
}
