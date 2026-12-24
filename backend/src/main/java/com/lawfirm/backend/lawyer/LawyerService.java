package com.lawfirm.backend.lawyer;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.util.Slugs;
import com.lawfirm.backend.lawyer.LawyerDtos.LawyerRequest;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LawyerService {

    private final LawyerProfileRepository profiles;
    private final UserService users;
    private final AuditService audit;

    public LawyerProfile get(String id) {
        return profiles.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ luật sư"));
    }

    /** A null id creates; otherwise the profile is replaced. Its slug stays, so public links keep working. */
    @Transactional
    public LawyerProfile save(String id, LawyerRequest request) {
        LawyerProfile profile;
        if (id == null) {
            if (!StringUtils.hasText(request.userId())) {
                throw BusinessRuleException.badRequest("Vui lòng chọn tài khoản luật sư");
            }
            profile = new LawyerProfile();
            profile.setUserId(users.getAssignable(request.userId(), List.of(RoleName.LAWYER)).getId());
            if (profiles.existsByUserId(profile.getUserId())) {
                throw BusinessRuleException.conflict("Luật sư này đã có hồ sơ");
            }
            profile.setSlug(Slugs.unique(request.name(), slug -> profiles.existsBySlugAndIdNot(slug, profile.getId())));
        } else {
            profile = get(id);
        }
        if (request.isPublished() && (!StringUtils.hasText(request.professionalTitle())
                || !StringUtils.hasText(request.experience()))) {
            throw BusinessRuleException.badRequest("Cần có chức danh và kinh nghiệm trước khi công khai");
        }
        boolean wasPublished = profile.isPublished();
        profile.setName(request.name().trim());
        profile.setProfessionalTitle(request.professionalTitle());
        profile.setPracticeAreas(request.practiceAreas() == null ? null : String.join(",", request.practiceAreas()));
        profile.setBiography(request.biography());
        profile.setExperience(request.experience());
        profile.setQualifications(request.qualifications());
        profile.setPortraitUrl(StringUtils.hasText(request.portraitUrl()) ? request.portraitUrl() : null);
        profile.setPublished(request.isPublished());
        audit.record(id == null ? "CREATE" : "UPDATE", "LAWYER_PROFILE", profile.getId(),
                id == null ? null : Map.of("published", wasPublished), Map.of("published", profile.isPublished()));
        return profiles.save(profile);
    }
}
