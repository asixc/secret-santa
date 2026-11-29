package dev.jotxee.secretsanta.controller;

import dev.jotxee.secretsanta.entity.Usuario;
import dev.jotxee.secretsanta.security.ParticipanteUserDetails;
import dev.jotxee.secretsanta.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MyProfileControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private MyProfileController controller;

    @Test
    void overlongProfileFieldReturnsValidationMessageInsteadOfDatabaseFailure() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        usuario.setEmail("usuario@example.com");
        String validationMessage = "Talla de camisa no puede superar 100 caracteres";
        when(usuarioService.obtenerPorEmail(usuario.getEmail())).thenReturn(usuario);
        when(usuarioService.actualizarPerfilSorteo(7L, 10L, "x".repeat(101), "42", "43", "L", "Preferencias"))
                .thenThrow(new IllegalArgumentException(validationMessage));
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        String view = controller.actualizarPerfilSorteo(
                new ParticipanteUserDetails(usuario), 10L,
                "x".repeat(101), "42", "43", "L", "Preferencias", redirectAttributes
        );

        assertEquals("redirect:/my-profile", view);
        assertEquals(validationMessage, redirectAttributes.getFlashAttributes().get("error"));
        verify(usuarioService).actualizarPerfilSorteo(7L, 10L, "x".repeat(101), "42", "43", "L", "Preferencias");
    }
}
