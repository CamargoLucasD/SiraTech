package backend;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Ordem do escritório (sistema SiraTech) para o jogo (simulador).
 * O sistema grava como "Pendente"; o simulador executa e marca "Feita" (ou "Falhou") com o resultado.
 * Tabela jogo_ordem, criada sozinha pelo Hibernate. Classe IGUAL nos dois projetos.
 */
@Entity
@Table(name = "jogo_ordem")
public class JogoOrdem {

    public static final String REGAR = "REGAR", COLHER = "COLHER", PLANTAR = "PLANTAR", LEITE = "LEITE",
        COCHO = "COCHO", RESGATAR = "RESGATAR", VENDER_CELEIRO = "VENDER_CELEIRO";
    public static final String PENDENTE = "Pendente", EM_ANDAMENTO = "Em andamento", FEITA = "Feita", FALHOU = "Falhou", CANCELADA = "Cancelada";
    /** Quem cumpre: o peão na hora (AUTOMATICO, padrão) ou o fazendeiro do jogo, andando até o lugar (TAREFA). */
    public static final String AUTOMATICO = "AUTOMATICO", TAREFA = "TAREFA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "fazenda_id")
    private Integer fazendaId;

    @Column(name = "fazenda_nome")
    private String fazendaNome;

    @Column(name = "tipo")
    private String tipo;

    @Column(name = "parametro")
    private String parametro;

    @Column(name = "status")
    private String status;

    @Column(name = "resultado")
    private String resultado;

    @Column(name = "usuario")
    private String usuario;

    @Column(name = "modo")
    private String modo;

    @Column(name = "criado_em")
    private LocalDateTime criadoEm;

    @Column(name = "feito_em")
    private LocalDateTime feitoEm;

    public JogoOrdem() {}

    public JogoOrdem(Integer fazendaId, String fazendaNome, String tipo, String parametro, String usuario) {
        this.fazendaId = fazendaId;
        this.fazendaNome = fazendaNome;
        this.tipo = tipo;
        this.parametro = parametro;
        this.usuario = usuario;
        this.status = PENDENTE;
        this.criadoEm = LocalDateTime.now();
    }

    /** Nome da ordem para mostrar na tela. */
    public String descricao() {
        String p = parametro != null ? parametro.charAt(0) + parametro.substring(1).toLowerCase() : "";
        return switch (tipo == null ? "" : tipo) {
            case REGAR -> "Regar a horta";
            case COLHER -> "Colher a horta";
            case PLANTAR -> "Plantar " + p.toLowerCase() + " nos canteiros livres";
            case LEITE -> "Recolher o leite";
            case COCHO -> "Encher o cocho";
            case RESGATAR -> "Buscar as vacas fugidas";
            case VENDER_CELEIRO -> "Vender o celeiro no Mercado";
            default -> String.valueOf(tipo);
        };
    }

    public int getId() { return id; }
    public Integer getFazendaId() { return fazendaId; }
    public void setFazendaId(Integer v) { this.fazendaId = v; }
    public String getFazendaNome() { return fazendaNome; }
    public void setFazendaNome(String v) { this.fazendaNome = v; }
    public String getTipo() { return tipo; }
    public void setTipo(String v) { this.tipo = v; }
    public String getParametro() { return parametro; }
    public void setParametro(String v) { this.parametro = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getResultado() { return resultado; }
    public void setResultado(String v) { this.resultado = v; }
    public String getModo() { return modo; }
    public void setModo(String v) { this.modo = v; }
    public boolean isTarefa() { return TAREFA.equals(modo); }
    public String getUsuario() { return usuario; }
    public void setUsuario(String v) { this.usuario = v; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime v) { this.criadoEm = v; }
    public LocalDateTime getFeitoEm() { return feitoEm; }
    public void setFeitoEm(LocalDateTime v) { this.feitoEm = v; }
}
