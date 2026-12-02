package org.openedx.discovery.presentation.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.openedx.core.config.Config
import org.openedx.core.data.storage.CorePreferences
import org.openedx.core.system.connection.NetworkConnection
import org.openedx.core.system.notifier.CourseDashboardUpdate
import org.openedx.core.system.notifier.DiscoveryNotifier
import org.openedx.core.worker.CalendarSyncScheduler
import org.openedx.discovery.R
import org.openedx.discovery.domain.interactor.DiscoveryInteractor
import org.openedx.discovery.domain.model.Course
import org.openedx.discovery.presentation.DiscoveryAnalytics
import org.openedx.discovery.presentation.DiscoveryAnalyticsEvent
import org.openedx.discovery.presentation.DiscoveryAnalyticsKey
import org.openedx.foundation.presentation.BaseViewModel
import org.openedx.foundation.system.ResourceManager
import java.util.Date

class CourseDetailsViewModel(
    val courseId: String,
    private val config: Config,
    private val corePreferences: CorePreferences,
    private val networkConnection: NetworkConnection,
    private val interactor: DiscoveryInteractor,
    private val resourceManager: ResourceManager,
    private val notifier: DiscoveryNotifier,
    private val analytics: DiscoveryAnalytics,
    private val calendarSyncScheduler: CalendarSyncScheduler,
) : BaseViewModel(resourceManager) {
    val apiHostUrl get() = config.getApiHostURL()
    val isUserLoggedIn get() = corePreferences.user != null
    val isRegistrationEnabled: Boolean get() = config.isRegistrationEnabled()

    private val _uiState = MutableLiveData<CourseDetailsUIState>(CourseDetailsUIState.Loading)
    val uiState: LiveData<CourseDetailsUIState>
        get() = _uiState

    private var course: Course? = null

    val hasInternetConnection: Boolean
        get() = networkConnection.isOnline()

    init {
        getCourseDetail()
    }

    fun getCourseDetail() {
        _uiState.value = CourseDetailsUIState.Loading
        viewModelScope.launch {
            try {
                course = if (hasInternetConnection) {
                    interactor.getCourseDetails(courseId)
                } else {
                    interactor.getCourseDetailsFromCache(courseId)
                }
                course?.let {
                    _uiState.value = CourseDetailsUIState.CourseData(
                        course = it,
                        isUserLoggedIn = isUserLoggedIn,
                        canEnroll = checkCanEnroll(it), // WB: invite-only
                    )
                } ?: run {
                    handleErrorUiMessage(
                        throwable = null,
                    )
                }
            } catch (e: Exception) {
                handleErrorUiMessage(
                    throwable = e,
                )
            }
        }
    }

    fun enrollInACourse(id: String, title: String) {
        viewModelScope.launch {
            try {
                val courseData = _uiState.value
                if (courseData is CourseDetailsUIState.CourseData) {
                    courseEnrollClickedEvent(id, title)
                }
                interactor.enrollInACourse(id)
                val course = interactor.getCourseDetails(id)
                if (courseData is CourseDetailsUIState.CourseData) {
                    _uiState.value = courseData.copy(course = course)
                    courseEnrollSuccessEvent(id, title)
                    calendarSyncScheduler.requestImmediateSync(id)
                    notifier.send(CourseDashboardUpdate())
                }
            } catch (e: Exception) {
                handleErrorUiMessage(
                    throwable = e,
                )
            }
        }
    }

    fun getCourseAboutBody(bgColor: ULong, textColor: ULong): String {
        val darkThemeStyle = "<style>\n" +
                "      * {\n" +
                "        margin: 0;\n" +
                "        padding: 0;\n" +
                "      }\n" +
                "      body {\n" +
                "        background-color: #${getColorFromULong(bgColor)};\n" +
                "        color: #${getColorFromULong(textColor)};\n" +
                "        margin: 0;\n" +
                "        padding: 0;\n" +
                "        line-height: 1.5;\n" +
                "      }\n" +
                "      p, div, h1, h2, h3, h4, h5, h6 {\n" +
                "        margin: 0 !important;\n" +
                "        padding: 0 !important;\n" +
                "      }\n" +
                "    </style>"
        val buff = StringBuffer().apply {
            if (bgColor != ULong.MIN_VALUE) append(darkThemeStyle)
            append("<body>")
            append("<div class=\"header\">")
            append(course?.overview ?: "")
            append("</div>")
            append("</body>")
        }
        return buff.toString()
    }

    private fun getColorFromULong(color: ULong): String {
        if (color == ULong.MIN_VALUE) return "black"
        return java.lang.Long.toHexString(color.toLong()).substring(
            startIndex = 2,
            endIndex = 8
        )
    }

    private fun courseEnrollClickedEvent(courseId: String, courseTitle: String) {
        logEvent(DiscoveryAnalyticsEvent.COURSE_ENROLL_CLICKED, courseId, courseTitle)
    }

    private fun courseEnrollSuccessEvent(courseId: String, courseTitle: String) {
        logEvent(DiscoveryAnalyticsEvent.COURSE_ENROLL_SUCCESS, courseId, courseTitle)
    }

    private fun logEvent(
        event: DiscoveryAnalyticsEvent,
        courseId: String,
        courseTitle: String,
    ) {
        analytics.logEvent(
            event.eventName,
            buildMap {
                put(DiscoveryAnalyticsKey.NAME.key, event.biValue)
                put(DiscoveryAnalyticsKey.COURSE_ID.key, courseId)
                put(DiscoveryAnalyticsKey.COURSE_NAME.key, courseTitle)
                put(DiscoveryAnalyticsKey.CONVERSION.key, courseId)
            }
        )
    }

    // WB: invite-only — popup text; null while loading. Fetched once, on first tap.
    private val _inviteInstructions = MutableStateFlow<String?>(null)
    val inviteInstructions = _inviteInstructions.asStateFlow()

    // WB: invite-only — only invitation-only / not-yet-open courses make the extra request.
    // Any failure shows Enroll, so this can never block enrollment.
    private suspend fun checkCanEnroll(course: Course): Boolean {
        val notOpenYet = course.enrollmentStart?.after(Date()) == true
        if (course.isEnrolled || !hasInternetConnection || (!course.invitationOnly && !notOpenYet)) {
            return true
        }
        return runCatching { interactor.canEnroll(course.courseId) }.getOrDefault(true)
    }

    // WB: invite-only — blank field, null, 404 or network error → web's default message
    fun loadInviteInstructions() {
        if (_inviteInstructions.value != null) return
        viewModelScope.launch {
            val html = runCatching { interactor.getInviteInstructions(courseId) }.getOrNull()
            _inviteInstructions.value = html?.takeIf { it.isNotBlank() }
                ?: resourceManager.getString(
                    R.string.discovery_invite_instructions_default,
                    config.getFeedbackEmailAddress()
                )
        }
    }
}
