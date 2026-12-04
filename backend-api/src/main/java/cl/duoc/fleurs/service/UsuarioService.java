package cl.duoc.fleurs.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.dto.UsuarioRequest;
import cl.duoc.fleurs.dto.UsuarioResponse;
import cl.duoc.fleurs.dto.UsuarioUpdateRequest;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final BoletaRepository boletaRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            BoletaRepository boletaRepository,
            PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.boletaRepository = boletaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarTodos() {
        return usuarioRepository.findAll().stream()
            .map(UsuarioResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(Long id) {
        return UsuarioResponse.fromEntity(buscarEntidadPorId(id));
    }

    @Transactional
    public UsuarioResponse crear(UsuarioRequest request) {
        String email = normalizeEmail(request.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe un usuario registrado con el correo: " + email);
        }

        boolean activo = request.activo() == null || request.activo();
        Usuario usuario = new Usuario(
            request.nombre().trim(),
            request.apellidoPaterno().trim(),
            request.apellidoMaterno() != null ? request.apellidoMaterno().trim() : null,
            email,
            passwordEncoder.encode(request.password()),
            request.rol(),
            activo
        );

        return UsuarioResponse.fromEntity(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request) {
        Usuario usuario = buscarEntidadPorId(id);
        String nuevoEmail = normalizeEmail(request.email());

        usuarioRepository.findByEmail(nuevoEmail).ifPresent(existente -> {
            if (!existente.getId().equals(id)) {
                throw new ConflictException("Ya existe otro usuario con el correo: " + nuevoEmail);
            }
        });

        usuario.setNombre(request.nombre().trim());
        usuario.setApellidoPaterno(request.apellidoPaterno().trim());
        usuario.setApellidoMaterno(request.apellidoMaterno() != null ? request.apellidoMaterno().trim() : null);
        usuario.setEmail(nuevoEmail);
        usuario.setRol(request.rol());
        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }
        if (request.password() != null && !request.password().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.password()));
        }

        return UsuarioResponse.fromEntity(usuarioRepository.save(usuario));
    }

    @Transactional
    public void eliminar(Long id, String currentAdminEmail) {
        Usuario usuario = buscarEntidadPorId(id);
        if (currentAdminEmail != null && usuario.getEmail().equalsIgnoreCase(currentAdminEmail.trim())) {
            throw new BusinessException("Un administrador no puede eliminar su propia cuenta.");
        }
        if (!boletaRepository.findByUsuarioIdOrderByFechaEmisionDesc(id).isEmpty()) {
            throw new ConflictException(
                "No se puede eliminar el usuario '" + usuario.getEmail()
                    + "' porque registra boletas emitidas; desactívelo en su lugar."
            );
        }
        usuarioRepository.delete(usuario);
    }

    private Usuario buscarEntidadPorId(Long id) {
        return usuarioRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con id: " + id));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
