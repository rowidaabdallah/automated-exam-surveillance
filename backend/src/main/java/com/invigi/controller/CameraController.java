package com.invigi.controller;

import com.invigi.dto.ApiResponse;
import com.invigi.dto.CameraRequest;
import com.invigi.dto.CameraResponse;
import com.invigi.dto.PageResponse;
import com.invigi.model.User;
import com.invigi.service.CameraService;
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
@RequestMapping("/api/cameras")
public class CameraController {

    private final CameraService cameraService;

    public CameraController(CameraService cameraService) {
        this.cameraService = cameraService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CameraResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long classroomId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.ok(cameraService.list(search, classroomId, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CameraResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(cameraService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CameraResponse>> create(@Valid @RequestBody CameraRequest request,
                                                              @AuthenticationPrincipal User actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Camera created successfully", cameraService.create(request, actor)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CameraResponse>> update(@PathVariable Long id,
                                                              @Valid @RequestBody CameraRequest request,
                                                              @AuthenticationPrincipal User actor) {
        return ResponseEntity.ok(ApiResponse.ok("Camera updated successfully", cameraService.update(id, request, actor)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id,
                                                    @AuthenticationPrincipal User actor) {
        cameraService.delete(id, actor);
        return ResponseEntity.ok(ApiResponse.ok("Camera deleted successfully", null));
    }
}
