package com.invigi.controller;

import com.invigi.dto.ApiResponse;
import com.invigi.dto.ClassroomDetailsResponse;
import com.invigi.dto.ClassroomRequest;
import com.invigi.dto.ClassroomResponse;
import com.invigi.dto.PageResponse;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.User;
import com.invigi.service.ClassroomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/classrooms")
public class ClassroomController {

    private final ClassroomService classroomService;

    public ClassroomController(ClassroomService classroomService) {
        this.classroomService = classroomService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ClassroomResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ClassroomStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.ok(classroomService.list(search, status, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ClassroomDetailsResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(classroomService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ClassroomResponse>> create(@Valid @RequestBody ClassroomRequest request,
                                                                 @AuthenticationPrincipal User actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Classroom created successfully", classroomService.create(request, actor)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ClassroomResponse>> update(@PathVariable Long id,
                                                                 @Valid @RequestBody ClassroomRequest request,
                                                                 @AuthenticationPrincipal User actor) {
        return ResponseEntity.ok(ApiResponse.ok("Classroom updated successfully",
                classroomService.update(id, request, actor)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id,
                                                    @AuthenticationPrincipal User actor) {
        classroomService.delete(id, actor);
        return ResponseEntity.ok(ApiResponse.ok("Classroom deleted successfully", null));
    }
}
