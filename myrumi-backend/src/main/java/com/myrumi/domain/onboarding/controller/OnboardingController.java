package com.myrumi.domain.onboarding.controller;

import com.myrumi.common.dto.ResponseDto;
import com.myrumi.domain.onboarding.dto.*;
import com.myrumi.domain.onboarding.entity.OnboardingStatus;
import com.myrumi.domain.onboarding.service.OnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/onboarding")
@RequiredArgsConstructor
@Tag(name = "Onboarding", description = "초기 사용자 설정(온보딩) API")
public class OnboardingController {

    private final OnboardingService onboardingService;

    @PostMapping("/{userId}/start")
    @Operation(summary = "온보딩 시작", description = "사용자의 온보딩 상태를 초기화합니다.")
    public ResponseEntity<ResponseDto<Void>> startOnboarding(@PathVariable Long userId) {
        onboardingService.startOnboarding(userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseDto.success(null, "온보딩이 시작되었습니다."));
    }

    @PostMapping("/{userId}/profile")
    @Operation(summary = "1단계: 프로필 저장", description = "기본 프로필 정보를 저장합니다.")
    public ResponseEntity<ResponseDto<Void>> saveProfile(
            @PathVariable Long userId, @Valid @RequestBody OnboardingProfileDto dto) {
        onboardingService.saveProfile(userId, dto);
        return ResponseEntity.ok(ResponseDto.success(null, "프로필이 저장되었습니다."));
    }

    @PostMapping("/{userId}/health")
    @Operation(summary = "2단계: 건강 정보 저장", description = "질환, 약물 등 건강 정보를 저장합니다.")
    public ResponseEntity<ResponseDto<Void>> saveHealth(
            @PathVariable Long userId, @Valid @RequestBody OnboardingHealthDto dto) {
        onboardingService.saveHealth(userId, dto);
        return ResponseEntity.ok(ResponseDto.success(null, "건강 정보가 저장되었습니다."));
    }

    @PostMapping("/{userId}/guardians")
    @Operation(summary = "3단계: 보호자 정보 저장", description = "보호자 및 비상 연락처를 저장합니다.")
    public ResponseEntity<ResponseDto<Void>> saveGuardians(
            @PathVariable Long userId, @Valid @RequestBody OnboardingGuardiansDto dto) {
        onboardingService.saveGuardians(userId, dto);
        return ResponseEntity.ok(ResponseDto.success(null, "보호자 정보가 저장되었습니다."));
    }

    @PostMapping("/{userId}/preferences")
    @Operation(summary = "4단계: 선호도 저장", description = "취미, 기상 시간 등 생활 패턴을 저장합니다.")
    public ResponseEntity<ResponseDto<Void>> savePreferences(
            @PathVariable Long userId, @Valid @RequestBody OnboardingPreferencesDto dto) {
        onboardingService.savePreferences(userId, dto);
        return ResponseEntity.ok(ResponseDto.success(null, "선호도 정보가 저장되었습니다."));
    }

    @GetMapping("/{userId}/status")
    @Operation(summary = "온보딩 진행 상태 조회", description = "현재 온보딩 진행률과 완료 여부를 확인합니다.")
    public ResponseEntity<ResponseDto<OnboardingCompleteResponseDto>> getOnboardingStatus(@PathVariable Long userId) {
        OnboardingCompleteResponseDto response = onboardingService.getCompleteResponse(userId);
        return ResponseEntity.ok(ResponseDto.success(response));
    }
}