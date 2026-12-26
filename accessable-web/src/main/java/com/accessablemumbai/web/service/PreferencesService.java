package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.PreferencesResponse;
import com.accessablemumbai.web.dto.PreferencesUpdateRequest;
import com.accessablemumbai.web.persistence.entity.PreferencesEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.repository.PreferencesRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Manages per-user accessibility and UI preferences scoped strictly to the owning user. */
@Service
public class PreferencesService {

    private final PreferencesRepository preferencesRepository;
    private final UserRepository userRepository;

    public PreferencesService(
            PreferencesRepository preferencesRepository,
            UserRepository userRepository) {
        this.preferencesRepository = preferencesRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PreferencesResponse getForUser(long userId) {
        PreferencesEntity entity = loadOrCreate(userId);
        return toResponse(entity);
    }

    @Transactional
    public PreferencesResponse updateForUser(long userId, PreferencesUpdateRequest request) {
        PreferencesEntity entity = loadOrCreate(userId);
        if (request.stepFree() != null) {
            entity.setStepFree(request.stepFree());
        }
        if (request.avoidUnknown() != null) {
            entity.setAvoidUnknown(request.avoidUnknown());
        }
        entity.setMinWidthCm(request.minWidthCm());
        entity.setMaxSlopePercent(request.maxSlopePercent());
        if (request.voiceAssistance() != null) {
            entity.setVoiceAssistance(request.voiceAssistance());
        }
        if (request.tactileGuidance() != null) {
            entity.setTactileGuidance(request.tactileGuidance());
        }
        if (request.audibleGuidance() != null) {
            entity.setAudibleGuidance(request.audibleGuidance());
        }
        if (request.highContrast() != null) {
            entity.setHighContrast(request.highContrast());
        }
        if (request.largeText() != null) {
            entity.setLargeText(request.largeText());
        }
        if (request.visualGuidance() != null) {
            entity.setVisualGuidance(request.visualGuidance());
        }
        if (request.vibrationGuidance() != null) {
            entity.setVibrationGuidance(request.vibrationGuidance());
        }

        PreferencesEntity saved = preferencesRepository.save(entity);
        return toResponse(saved);
    }

    private PreferencesEntity loadOrCreate(long userId) {
        return preferencesRepository.findById(userId)
                .orElseGet(() -> {
                    UserEntity user = userRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
                    PreferencesEntity created = new PreferencesEntity();
                    created.setUser(user);
                    return preferencesRepository.save(created);
                });
    }

    private static PreferencesResponse toResponse(PreferencesEntity entity) {
        return new PreferencesResponse(
                entity.getUserId(),
                entity.isStepFree(),
                entity.isAvoidUnknown(),
                entity.getMinWidthCm(),
                entity.getMaxSlopePercent(),
                entity.isVoiceAssistance(),
                entity.isTactileGuidance(),
                entity.isAudibleGuidance(),
                entity.isHighContrast(),
                entity.isLargeText(),
                entity.isVisualGuidance(),
                entity.isVibrationGuidance());
    }
}
