package com.lawfirm.backend.lawyer;

import com.lawfirm.backend.seo.SeoDtos.SeoResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Arrays;
import java.util.List;

public final class LawyerDtos {

    private LawyerDtos() {
    }

    /** {@code userId} is read on creation only; a profile never moves to another account. */
    public record LawyerRequest(String userId, @NotBlank @Size(max = 255) String name,
                                @Size(max = 255) String professionalTitle,
                                List<@NotBlank @Pattern(regexp = "[^,]+") @Size(max = 60) String> practiceAreas,
                                @Size(max = 15000) String biography, @Size(max = 15000) String experience,
                                @Size(max = 15000) String qualifications,
                                @Pattern(regexp = "^(/api/v1/media/[0-9a-f-]{36})?$", message = "Hãy tải ảnh lên hệ thống")
                                String portraitUrl, boolean isPublished) {
    }

    /** The public view: no account id, no email. */
    public record PublicLawyerResponse(String name, String slug, String professionalTitle, List<String> practiceAreas,
                                       String biography, String experience, String qualifications, String portraitUrl,
                                       SeoResponse seo) {
        static PublicLawyerResponse of(LawyerProfile p, SeoResponse seo) {
            return new PublicLawyerResponse(p.getName(), p.getSlug(), p.getProfessionalTitle(), split(p.getPracticeAreas()),
                    p.getBiography(), p.getExperience(), p.getQualifications(), p.getPortraitUrl(), seo);
        }
    }

    public record LawyerResponse(String id, String userId, String name, String slug, String professionalTitle,
                                 List<String> practiceAreas, String biography, String experience,
                                 String qualifications, String portraitUrl, boolean isPublished) {
        static LawyerResponse of(LawyerProfile p) {
            return new LawyerResponse(p.getId(), p.getUserId(), p.getName(), p.getSlug(), p.getProfessionalTitle(),
                    split(p.getPracticeAreas()), p.getBiography(), p.getExperience(), p.getQualifications(),
                    p.getPortraitUrl(), p.isPublished());
        }
    }

    private static List<String> split(String areas) {
        return areas == null || areas.isBlank() ? List.of() : Arrays.stream(areas.split(",")).map(String::trim).toList();
    }
}
