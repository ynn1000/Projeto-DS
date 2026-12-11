package ds.FinHut8.auth;

import ds.FinHut8.auth.dtos.AuthRequestDTO;
import ds.FinHut8.auth.dtos.AuthResponseDTO;
import ds.FinHut8.user.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;

    public AuthService(AuthenticationManager authenticationManager, TokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    public AuthResponseDTO login(AuthRequestDTO dados){
        try {
            var usernamePassword = new UsernamePasswordAuthenticationToken(dados.email(), dados.senha());
            var auth = this.authenticationManager.authenticate(usernamePassword);
            var token = tokenService.generateToken((User) auth.getPrincipal());

            return new AuthResponseDTO(token);
        }
        catch (UsernameNotFoundException erro) {
            log.warn("Tentativa de login: usuário não encontrado ({})", dados.email());
            throw new BadCredentialsException("Credenciais inválidas");
        }
        catch (BadCredentialsException erro) {
            log.warn("Tentativa de login: senha inválida para ({})", dados.email());
            throw erro;
        }
        catch (AuthenticationException erro) {
            log.warn("Tentativa de login: autenticação rejeitada para ({})", dados.email());
            throw new BadCredentialsException("Credenciais inválidas");
        }
    }
}

