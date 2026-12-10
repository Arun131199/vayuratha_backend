package com.vayurathaEcom.vayuecom.service.taskServices;

import com.vayurathaEcom.vayuecom.DTO.TaskDtos.*;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.TaskEntity;
import com.vayurathaEcom.vayuecom.enitity.TaskRemark;
import com.vayurathaEcom.vayuecom.enums.Priority;
import com.vayurathaEcom.vayuecom.enums.Status;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.tasks.TaskRemarkRepository;
import com.vayurathaEcom.vayuecom.repository.tasks.TasksRepository;
import com.vayurathaEcom.vayuecom.repository.tasks.TasksRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TasksRepository taskRepository;
    private final TaskRemarkRepository taskRemarkRepository;
    private final CompanyUserRepository companyUserRepository;

    @Transactional(readOnly = true)
    public List<AssigneeOption> assignees() {
        return companyUserRepository.findAll().stream()
                .filter(u -> u.getActive() == null || Boolean.TRUE.equals(u.getActive()))
                .sorted(Comparator.comparing(u -> u.getName() != null ? u.getName().toLowerCase() : ""))
                .map(u -> new AssigneeOption(u.getId(), u.getName(), u.getEmail()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listAllTasks() {
        return attachRemarks(taskRepository.findAllByOrderByCreatedAtDesc());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listMyTasks(Long companyUserId) {
        return attachRemarks(taskRepository.findByAssignedToUserIdOrderByDueDateAscIdDesc(companyUserId));
    }

    @Transactional
    public TaskResponse createTask(CreateTaskRequest req, String createdBy) {
        CompanyUser assignee = companyUserRepository.findById(req.assignedToUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned company user not found"));

        TaskEntity entity = TaskEntity.builder()
                .title(req.title().trim())
                .description(req.description() != null ? req.description().trim() : "")
                .dueDate(req.dueDate())
                .priority(req.priority() != null ? req.priority() : Priority.MEDIUM)
                .status(Status.PENDING)
                .assignedToUserId(assignee.getId())
                .assignedToName(assignee.getName())
                .createdBy(createdBy)
                .build();

        TaskEntity saved = taskRepository.save(entity);
        return toResponse(saved, List.of());
    }

    @Transactional
    public TaskResponse updateStatus(Long taskId, Status status, Long currentCompanyUserId, boolean isAdmin) {
        TaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));

        if (!isAdmin && !task.getAssignedToUserId().equals(currentCompanyUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only update your assigned tasks");
        }

        task.setStatus(status);
        TaskEntity saved = taskRepository.save(task);
        List<TaskRemarkResponse> remarks = taskRemarkRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId)
                .stream()
                .map(this::toRemarkResponse)
                .toList();

        return toResponse(saved, remarks);
    }

    @Transactional
    public TaskRemarkResponse addRemark(Long taskId, String remarkText, Long currentCompanyUserId, boolean isAdmin) {
        TaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));

        if (!isAdmin && !task.getAssignedToUserId().equals(currentCompanyUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the assigned user or admin can add remarks");
        }

        CompanyUser author = companyUserRepository.findById(currentCompanyUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Company user not found"));

        String authorName = (author.getName() != null && !author.getName().isBlank())
                ? author.getName()
                : author.getEmail();

        TaskRemark saved = taskRemarkRepository.save(
                TaskRemark.builder()
                        .taskId(taskId)
                        .authorUserId(author.getId())
                        .authorName(authorName)
                        .remark(remarkText.trim())
                        .build()
        );

        return toRemarkResponse(saved);
    }

    @Transactional
    public void deleteTask(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found");
        }
        taskRepository.deleteById(taskId);
    }

    private List<TaskResponse> attachRemarks(List<TaskEntity> tasks) {
        if (tasks.isEmpty()) return List.of();
        List<Long> taskIds = tasks.stream().map(TaskEntity::getId).toList();
        Map<Long, List<TaskRemarkResponse>> byTaskId = taskRemarkRepository.findByTaskIdInOrderByCreatedAtAscIdAsc(taskIds)
                .stream()
                .map(this::toRemarkResponse)
                .collect(Collectors.groupingBy(TaskRemarkResponse::taskId));

        return tasks.stream()
                .map(t -> toResponse(t, byTaskId.getOrDefault(t.getId(), List.of())))
                .toList();
    }

    private TaskResponse toResponse(TaskEntity t, List<TaskRemarkResponse> remarks) {
        return new TaskResponse(
                t.getId(),
                t.getTitle(),
                t.getDescription(),
                t.getDueDate(),
                t.getPriority(),
                t.getStatus(),
                t.getAssignedToUserId(),
                t.getAssignedToName(),
                t.getCreatedBy(),
                t.getCreatedAt(),
                remarks
        );
    }

    private TaskRemarkResponse toRemarkResponse(TaskRemark r) {
        return new TaskRemarkResponse(
                r.getId(),
                r.getTaskId(),
                r.getAuthorUserId(),
                r.getAuthorName(),
                r.getRemark(),
                r.getCreatedAt()
        );
    }
}