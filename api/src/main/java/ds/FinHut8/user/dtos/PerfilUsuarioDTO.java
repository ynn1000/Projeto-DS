package ds.FinHut8.user.dtos;

import ds.FinHut8.user.enums.Curso;
import ds.FinHut8.user.enums.UserRole;

import java.time.OffsetDateTime;

public class PerfilUsuarioDTO {
    private final String nome;
    private final String email;
    private final String matricula;
    private final Curso curso;
    private final UserRole role;
    private final String semestreIngresso;
    private final OffsetDateTime dataCriacao;
    private final boolean ativo;
    private final long totalSolicitacoes;

    public PerfilUsuarioDTO(
            String nome,
            String email,
            String matricula,
            Curso curso,
            UserRole role,
            String semestreIngresso,
            OffsetDateTime dataCriacao,
            boolean ativo,
            long totalSolicitacoes
    ) {
        this.nome = nome;
        this.email = email;
        this.matricula = matricula;
        this.curso = curso;
        this.role = role;
        this.semestreIngresso = semestreIngresso;
        this.dataCriacao = dataCriacao;
        this.ativo = ativo;
        this.totalSolicitacoes = totalSolicitacoes;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getMatricula() {
        return matricula;
    }

    public Curso getCurso() {
        return curso;
    }

    public UserRole getRole() {
        return role;
    }

    public String getSemestreIngresso() {
        return semestreIngresso;
    }

    public OffsetDateTime getDataCriacao() {
        return dataCriacao;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public long getTotalSolicitacoes() {
        return totalSolicitacoes;
    }
}
