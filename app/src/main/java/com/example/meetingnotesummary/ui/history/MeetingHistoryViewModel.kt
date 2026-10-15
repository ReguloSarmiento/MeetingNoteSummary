package com.example.meetingnotesummary.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.data.local.MeetingWithTurns
import com.example.meetingnotesummary.data.repository.MeetingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Data state wrapper for the meeting history details feature.
 * 
 * @property selectedMeeting The currently active meeting details and speaker turns object if any.
 * @property isLoadingDetail Boolean representing if a meeting detail record is currently loading from the database.
 */
data class HistoryUiState(
    val selectedMeeting: MeetingWithTurns? = null,
    val isLoadingDetail: Boolean = false
)

/**
 * ViewModel responsible for managing the list of historical meetings and their corresponding drill-down details states.
 */
@HiltViewModel
class MeetingHistoryViewModel @Inject constructor(
    private val repository: MeetingRepository
) : ViewModel() {

    /**
     * A stateful flow emitting a cached list of historical [MeetingEntity] logs retrieved from local persistence.
     */
    val meetings: StateFlow<List<MeetingEntity>> = repository.allMeetings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow(HistoryUiState())
    
    /**
     * Observable state holder flow exposing the active detailed [HistoryUiState].
     */
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    /**
     * Selects a single meeting record by its unique ID and asynchronously triggers loading its full diarized text.
     * 
     * @param meetingId The ID of the targeted meeting.
     */
    fun selectMeeting(meetingId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDetail = true) }
            val meeting = repository.getMeeting(meetingId)
            _uiState.update {
                it.copy(
                    selectedMeeting = meeting,
                    isLoadingDetail = false
                )
            }
        }
    }

    /**
     * Deletes a meeting from persistence and clears it from selected detail state if active.
     * 
     * @param meetingId The ID of the meeting to delete.
     */
    fun deleteMeeting(meetingId: Long) {
        viewModelScope.launch {
            repository.deleteMeeting(meetingId)
            _uiState.update { current ->
                if (current.selectedMeeting?.meeting?.id == meetingId) {
                    current.copy(selectedMeeting = null)
                } else {
                    current
                }
            }
        }
    }

    /**
     * Renames an existing meeting title.
     * 
     * @param meetingId The ID of the meeting.
     * @param newTitle The new title string.
     */
    fun renameMeeting(meetingId: Long, newTitle: String) {
        viewModelScope.launch {
            if (newTitle.isNotBlank()) {
                repository.updateMeetingTitle(meetingId, newTitle)
                selectMeeting(meetingId)
            }
        }
    }
}
