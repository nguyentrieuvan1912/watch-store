package iuh.fit.watchstore.service.imp;

import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.Role;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.NotificationService;
import iuh.fit.watchstore.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    UserRepository userRepository;
    @Mock
    OrderRepository orderRepository;
    @Mock
    NotificationService notificationService;
    UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(
                userRepository,
                orderRepository,
                notificationService);
    }

    @Test
    void getAllUsers_returnsRepositoryList() {
        List<User> users = List.of(User.builder().id(1L).email("a@test.com").build());
        when(userRepository.findAll()).thenReturn(users);
        assertSame(users, userService.getAllUsers());
    }

    @Test
    void getUserById_exists_returnsUser() {
        User user = User.builder().id(1L).fullName("An").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        assertSame(user, userService.getUserById(1L));
    }

    @Test
    void getUserById_missing_throwsNotFound() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(404L));
    }

    @Test
    void createUser_savesAndSendsRegistrationEmail() {
        User user = User.builder().email("a@test.com").fullName("An").build();
        when(userRepository.save(user)).thenReturn(user);
        assertSame(user, userService.createUser(user));
        verify(notificationService).sendRegistrationEmail("a@test.com", "An");
    }

    @Test
    void updateUser_updatesFields() {
        User current = User.builder().id(2L).fullName("Old").phone("111").address("Old address").role(Role.CUSTOMER)
                .build();
        User details = User.builder().fullName("New").phone("222").address("New address").role(Role.ADMIN).build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(current));
        when(userRepository.save(current)).thenReturn(current);
        User result = userService.updateUser(2L, details);
        assertEquals("New", result.getFullName());
        assertEquals("222", result.getPhone());
        assertEquals("New address", result.getAddress());
        assertEquals(Role.ADMIN, result.getRole());
    }

    @Test
    void deleteUser_missing_throwsNotFound() {
        when(userRepository.existsById(3L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> userService.deleteUser(3L));
        verify(userRepository, never()).deleteById(anyLong());
    }

    @Test
    void deleteUser_hasOrders_throwsInvalidOperation() {
        when(userRepository.existsById(4L)).thenReturn(true);
        when(orderRepository.existsByUser_Id(4L)).thenReturn(true);
        assertThrows(InvalidOperationException.class, () -> userService.deleteUser(4L));
        verify(userRepository, never()).deleteById(4L);
    }

    @Test
    void deleteUser_noOrders_deletesUser() {
        when(userRepository.existsById(5L)).thenReturn(true);
        when(orderRepository.existsByUser_Id(5L)).thenReturn(false);
        userService.deleteUser(5L);
        verify(userRepository).deleteById(5L);
    }

    @Test
    void updateUserStatus_changesStatusAndSaves() {
        User user = User.builder().id(6L).status(true).build();
        when(userRepository.findById(6L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        assertFalse(userService.updateUserStatus(6L, false).getStatus());
        verify(userRepository).save(user);
    }
}
