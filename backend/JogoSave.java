package backend;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Onde o jogo fica gravado no banco (tabela jogo_save, criada sozinha pelo Hibernate).
 * Uma linha por dono (id = 1). "dados" guarda moedas, nível, celeiro, hortas e missões
 * em texto simples, para o sistema (Fase 3) também conseguir ler.
 */
@Entity
@Table(name = "jogo_save")
public class JogoSave {

    @Id
    @Column(name = "id")
    private int id;

    @Column(name = "dados", columnDefinition = "text")
    private String dados;

    @Column(name = "moedas")
    private long moedas;

    @Column(name = "nivel")
    private int nivel;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    public JogoSave() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getDados() { return dados; }
    public void setDados(String dados) { this.dados = dados; }
    public long getMoedas() { return moedas; }
    public void setMoedas(long moedas) { this.moedas = moedas; }
    public int getNivel() { return nivel; }
    public void setNivel(int nivel) { this.nivel = nivel; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(LocalDateTime t) { this.atualizadoEm = t; }
}
