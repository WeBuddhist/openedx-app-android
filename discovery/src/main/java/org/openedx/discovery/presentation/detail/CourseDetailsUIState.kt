package org.openedx.discovery.presentation.detail

import org.openedx.discovery.domain.model.Course

sealed class CourseDetailsUIState {
    data class CourseData(
        val course: Course,
        val isUserLoggedIn: Boolean = false,
        val canEnroll: Boolean = true, // WB: invite-only
    ) : CourseDetailsUIState()

    data object Loading : CourseDetailsUIState()
}
