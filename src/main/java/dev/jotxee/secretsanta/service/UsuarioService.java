package dev.jotxee.secretsanta.service;

import dev.jotxee.secretsanta.entity.PerfilSorteo;
import dev.jotxee.secretsanta.entity.Sorteo;
import dev.jotxee.secretsanta.entity.Usuario;
import dev.jotxee.secretsanta.repository.PerfilSorteoRepository;
import dev.jotxee.secretsanta.repository.SorteoRepository;
import dev.jotxee.secretsanta.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioService {

    public static final String USUARIO_NO_ENCONTRADO = "Usuario no encontrado";
    public static final String PERFIL_NO_ENCONTRADO = "Perfil de sorteo no encontrado";
    public static final int MAX_SIZE_FIELD_LENGTH = 100;
    public static final int MAX_PREFERENCES_LENGTH = 5000;
    
    private final UsuarioRepository usuarioRepository;
    private final PerfilSorteoRepository perfilSorteoRepository;
    private final SorteoRepository sorteoRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordGeneratorService passwordGeneratorService;
    private final EmailService emailService;

    @Transactional
    public String regenerarYEnviarPassword(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException(USUARIO_NO_ENCONTRADO));

        String plainPassword = passwordGeneratorService.generatePassword();
        usuario.setPassword(passwordEncoder.encode(plainPassword));
        usuarioRepository.save(usuario);

        emailService.enviarPassword(usuario.getEmail(), usuario.getNombre(), plainPassword);
        log.info("Contraseña regenerada y enviada para usuario: {}", usuario.getNombre());

        return plainPassword;
    }

    @Transactional
    public PerfilSorteo actualizarPerfilSorteo(Long usuarioId, Long perfilId,
                                                String tallaCamisa, String tallaPantalon,
                                                String tallaZapato, String tallaChaqueta,
                                                String preferencias) {
        if (preferencias != null) {
            preferencias = preferencias.replace("\r\n", "\n").replace('\r', '\n');
        }
        validarLongitudMaxima("Talla de camisa", tallaCamisa, MAX_SIZE_FIELD_LENGTH);
        validarLongitudMaxima("Talla de pantalón", tallaPantalon, MAX_SIZE_FIELD_LENGTH);
        validarLongitudMaxima("Talla de zapato", tallaZapato, MAX_SIZE_FIELD_LENGTH);
        validarLongitudMaxima("Talla de chaqueta", tallaChaqueta, MAX_SIZE_FIELD_LENGTH);
        validarLongitudMaxima("Preferencias", preferencias, MAX_PREFERENCES_LENGTH);

        PerfilSorteo perfil = perfilSorteoRepository.findByIdAndUsuarioId(perfilId, usuarioId)
            .orElseThrow(() -> new SecurityException("No puedes modificar este perfil"));

        perfil.setTallaCamisa(tallaCamisa);
        perfil.setTallaPantalon(tallaPantalon);
        perfil.setTallaZapato(tallaZapato);
        perfil.setTallaChaqueta(tallaChaqueta);
        perfil.setPreferencias(preferencias);

        perfilSorteoRepository.save(perfil);
        log.info("Perfil del sorteo actualizado: {} del usuario: {}", perfil.getId(), perfil.getUsuario().getNombre());
        return perfil;
    }

    private void validarLongitudMaxima(String campo, String valor, int maxLength) {
        if (valor != null && valor.length() > maxLength) {
            throw new IllegalArgumentException(campo + " no puede superar " + maxLength + " caracteres");
        }
    }

    /**
     * Obtiene un usuario por email
     */
    @Transactional(readOnly = true)
    public Usuario obtenerPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException(USUARIO_NO_ENCONTRADO));
    }

    /**
     * Obtiene un usuario por ID
     */
    @Transactional(readOnly = true)
    public Usuario obtenerPorId(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new RuntimeException(USUARIO_NO_ENCONTRADO));
    }

    /**
     * Obtiene un perfil de sorteo por ID
     */
    @Transactional(readOnly = true)
    public PerfilSorteo obtenerPerfilPorId(Long perfilId) {
        return perfilSorteoRepository.findById(perfilId)
            .orElseThrow(() -> new RuntimeException(PERFIL_NO_ENCONTRADO));
    }

    /**
     * Obtiene todos los perfiles de sorteo de un usuario
     */
    @Transactional(readOnly = true)
    public List<PerfilSorteo> obtenerPerfilesDelUsuario(Long usuarioId) {
        List<PerfilSorteo> perfiles = perfilSorteoRepository.findByUsuarioId(usuarioId);
        
        // Ordenar por fecha de creación del sorteo descendente (más reciente primero)
        perfiles.sort((p1, p2) -> p2.getSorteo().getFechaCreacion().compareTo(p1.getSorteo().getFechaCreacion()));
        
        return perfiles;
    }

    /**
     * Obtiene todos los sorteos en los que participa un usuario
     */
    @Transactional(readOnly = true)
    public List<Sorteo> obtenerSorteosDelUsuario(Long usuarioId) {
        List<PerfilSorteo> perfiles = perfilSorteoRepository.findByUsuarioId(usuarioId);
        
        // Obtener los IDs únicos de sorteos
        List<Long> sorteoIds = perfiles.stream()
            .map(PerfilSorteo::getSorteo)
            .filter(Objects::nonNull)
            .map(Sorteo::getId)
            .distinct()
            .toList();

        if (sorteoIds.isEmpty()) {
            return List.of();
        }

        // Cargar sorteos con sus perfiles eagerly para evitar LazyInitializationException
        List<Sorteo> sorteos = sorteoRepository.findByIdInWithPerfiles(sorteoIds);
        
        // Ordenar por fecha de creación descendente (más reciente primero)
        sorteos.sort((s1, s2) -> s2.getFechaCreacion().compareTo(s1.getFechaCreacion()));
        
        return sorteos;
    }

    /**
     * Obtiene todos los perfiles de un sorteo específico
     */
    @Transactional(readOnly = true)
    public List<PerfilSorteo> obtenerPerfilesPorSorteo(Long sorteoId) {
        return perfilSorteoRepository.findBySorteoIdWithUsuario(sorteoId);
    }
    
    /**
     * Obtiene los sorteos compartidos entre dos usuarios de forma optimizada.
     * Usa una única consulta SQL en lugar de múltiples consultas y filtrado en memoria.
     */
    @Transactional(readOnly = true)
    public List<Sorteo> obtenerSorteosCompartidos(Long usuario1Id, Long usuario2Id) {
        List<Sorteo> sorteos = sorteoRepository.findSharedSorteos(usuario1Id, usuario2Id);
        
        // Ordenar por fecha de creación descendente (más reciente primero)
        sorteos.sort((s1, s2) -> s2.getFechaCreacion().compareTo(s1.getFechaCreacion()));
        
        return sorteos;
    }
}
