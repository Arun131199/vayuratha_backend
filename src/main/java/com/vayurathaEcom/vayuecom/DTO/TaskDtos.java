package com.vayurathaEcom.vayuecom.DTO;


import com.vayurathaEcom.vayuecom.enums.Priority;
import com.vayurathaEcom.vayuecom.enums.Status;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TaskDtos {

    private TaskDtos() {
    }

    public record CreateTaskRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @NotNull LocalDate dueDate,
            Priority priority,
            @NotNull Long assignedToUserId
    ) {
    }

    public record UpdateTaskStatusRequest(
            @NotNull Status status
    ) {
    }

    public record AddRemarkRequest(
            @NotBlank @Size(max = 2000) String remark
    ) {
    }

    public record AssigneeOption(
            Long id,
            String name,
            String email
    ) {
    }

    public record TaskRemarkResponse(
            Long id,
            Long taskId,
            Long authorUserId,
            String authorName,
            String remark,
            LocalDateTime createdAt
    ) {
    }

    public record TaskResponse(
            Long id,
            String title,
            String description,
            LocalDate dueDate,
            Priority priority,
            Status status,
            Long assignedToUserId,
            String assignedToName,
            String createdBy,
            LocalDateTime createdAt,
            List<TaskRemarkResponse> remarks
    ) {
    }
}