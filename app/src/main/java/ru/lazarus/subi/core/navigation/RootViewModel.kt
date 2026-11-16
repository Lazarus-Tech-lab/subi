package ru.lazarus.subi.core.navigation

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import ru.lazarus.subi.domain.model.Session
import ru.lazarus.subi.domain.repository.AuthRepository

/**
 * Корневое состояние навигации: сессия (docs/ARCHITECTURE.md §5).
 * `null` → стартовый маршрут — вход, иначе — основное приложение.
 */
@HiltViewModel
class RootViewModel @Inject constructor(
    authRepository: AuthRepository,
) : ViewModel() {

    val session: StateFlow<Session?> = authRepository.session
}
