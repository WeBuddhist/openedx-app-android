package org.openedx.discovery.data.model

import com.google.gson.annotations.SerializedName

// WB: invite-only — GET /api/courseware/course/{id} (standard Open edX, per-user)
data class CourseEnrollmentInfo(
    @SerializedName("can_enroll") val canEnroll: Boolean?,
)

// WB: invite-only — GET /api/courses/{id}/invite-instructions/ (sherab-custom-plugin)
data class InviteInstructions(
    @SerializedName("invite_instructions") val html: String?,
)
