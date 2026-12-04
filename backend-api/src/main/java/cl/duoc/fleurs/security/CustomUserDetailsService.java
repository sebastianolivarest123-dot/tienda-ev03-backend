package cl.duoc.fleurs.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.repository.UsuarioRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public CustomUserDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado con correo: " + normalizedEmail));

        return User.builder()
            .username(usuario.getEmail())
            .password(usuario.getPassword())
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name())))
            .disabled(!usuario.isActivo())
            .build();
    }
}
