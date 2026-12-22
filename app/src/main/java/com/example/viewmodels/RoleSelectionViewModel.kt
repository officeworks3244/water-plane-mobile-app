package com.example.viewmodels

import androidx.lifecycle.ViewModel
import com.example.models.RoleCatalogItem
import com.example.models.UiState
import com.example.models.UserRole
import com.example.repositories.DefaultRoleRepository
import com.example.repositories.RoleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RoleSelectionUiState(
  val rolesState: UiState<List<RoleCatalogItem>> = UiState.Idle,
  val selectedRole: UserRole? = null,
)

class RoleSelectionViewModel(
  private val roleRepository: RoleRepository = DefaultRoleRepository(),
) : ViewModel() {

  private val _uiState = MutableStateFlow(RoleSelectionUiState())
  val uiState: StateFlow<RoleSelectionUiState> = _uiState.asStateFlow()

  init {
    loadRoles()
  }

  fun loadRoles() {
    val roles = roleRepository.getAvailableRoles()
    _uiState.update {
      it.copy(
        rolesState = if (roles.isEmpty()) UiState.Empty else UiState.Success(roles),
      )
    }
  }

  fun onRoleHighlighted(role: UserRole) {
    _uiState.update { it.copy(selectedRole = role) }
  }
}
