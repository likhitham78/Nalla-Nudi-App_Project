package com.example.nalla_nudi.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nalla_nudi.data.repository.TermRepository
import com.example.nalla_nudi.model.Term
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class TermViewModel @Inject constructor(
    private val repository: TermRepository
) : ViewModel() {

    private val _selectedSubject = MutableStateFlow("All")
    val selectedSubject: StateFlow<String> = _selectedSubject

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Combine subject and query to create a reactive search results flow
    val searchResults: StateFlow<List<Term>> = combine(_selectedSubject, _searchQuery) { subject, query ->
        subject to query
    }.flatMapLatest { (subject, query) ->
        if (subject == "All") {
            repository.searchTerms(query)
        } else {
            repository.getTermsBySubject(subject).map { terms ->
                if (query.isEmpty()) terms
                else terms.filter {
                    it.englishTerm.contains(query, ignoreCase = true) ||
                            it.kannadaTerm.contains(query, ignoreCase = true)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _savedTerms = MutableStateFlow<List<Term>>(emptyList())
    val savedTerms: StateFlow<List<Term>> = _savedTerms

    private val _wordOfTheDay = MutableStateFlow<Term?>(null)
    val wordOfTheDay: StateFlow<Term?> = _wordOfTheDay

    init {
        loadWordOfTheDay()
        loadSavedTerms()
    }

    fun searchTerms(query: String) {
        _searchQuery.value = query
    }

    fun selectSubject(subject: String) {
        _selectedSubject.value = subject
    }

    fun toggleSaved(term: Term) {
        viewModelScope.launch {
            repository.updateSavedStatus(term.id, !term.isSaved)
            // The searchResults and savedTerms will update automatically if they are reactive
            loadSavedTerms()
            loadWordOfTheDay() // Refresh in case WOTD was toggled
        }
    }

    private fun loadSavedTerms() {
        viewModelScope.launch {
            repository.getSavedTerms().collectLatest {
                _savedTerms.value = it
            }
        }
    }

    private fun loadWordOfTheDay() {
        viewModelScope.launch {
            _wordOfTheDay.value = repository.getWordOfTheDay()
        }
    }
}