package backend;

import org.hibernate.Session;
import org.hibernate.query.Query;
import java.util.*;

public class AuthService {

    private Usuario usuarioLogado = null;
    private Fazenda fazendaAtiva  = null;
    /** true quando quem entrou usou uma senha fraca (ex.: 12345): o sistema pede uma nova antes de continuar. */
    private boolean senhaFraca = false;

    private final FazendaService fazendaService;

    private final Map<String,Integer> tentativas = new HashMap<>();
    private final Map<String,Long> bloqueados    = new HashMap<>();
    private static final int MAX_TENTATIVAS = 5;
    private static final long TEMPO_BLOQUEIO_MS = 5 * 60 * 1000L;

    public AuthService(FazendaService fazendaService) {
        this.fazendaService = fazendaService;
    }

    public String tentarLogin(String login, String senha) {
        if (bloqueados.containsKey(login)) {
            long restante = bloqueados.get(login) - System.currentTimeMillis();
            if (restante > 0) return "BLOQUEADO:" + (restante / 1000);
            else { bloqueados.remove(login); tentativas.remove(login); }
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<Usuario> q = session.createQuery(
                    "FROM Usuario u WHERE u.login = :login AND u.ativo = true", Usuario.class);
            q.setParameter("login", login);
            Usuario u = q.uniqueResult();
            if (u != null && Senhas.conferir(senha, u.getSenha())) {
                if (!Senhas.estaCodificada(u.getSenha())) {
                    // Senha antiga em texto puro: converte para a forma protegida agora.
                    alterarSenha(u.getLogin(), senha);
                    u.setSenha(Senhas.codificar(senha));
                }
                usuarioLogado = u;
                senhaFraca = Senhas.fraca(senha, u.getLogin());

                if (fazendaAtiva == null) {
                    fazendaAtiva = fazendaService.getFazendaPrincipal();
                }

                tentativas.remove(login);
                bloqueados.remove(login);
                return "OK";
            } else {
                int t = tentativas.getOrDefault(login, 0) + 1;
                tentativas.put(login, t);
                if (t >= MAX_TENTATIVAS) {
                    bloqueados.put(login, System.currentTimeMillis() + TEMPO_BLOQUEIO_MS);
                    tentativas.remove(login);
                    return "BLOQUEADO:300";
                }
                return "FALHA:" + (MAX_TENTATIVAS - t);
            }
        } catch (Exception e) { e.printStackTrace(); return "FALHA:0"; }
    }

    public boolean login(String login, String senha) {
        return "OK".equals(tentarLogin(login, senha));
    }

    public boolean verificarSenha(String senha) {
        return usuarioLogado != null && Senhas.conferir(senha, usuarioLogado.getSenha());
    }

    public boolean cadastrarUsuario(String login, String senha, String perfil, String nomeCompleto) {
        if (!isAdmin()) return false; // só um administrador logado cria usuários
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            long existe = session.createQuery(
                    "SELECT COUNT(u) FROM Usuario u WHERE u.login = :login", Long.class)
                    .setParameter("login", login).uniqueResult();
            if (existe > 0) return false;
            session.beginTransaction();
            session.persist(new Usuario(login, Senhas.codificar(senha), perfil, nomeCompleto));
            session.getTransaction().commit(); Cache.limpar();
            return true;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    /** Troca a senha de quem está logado. Retorna null se deu certo, ou a mensagem de erro. */
    public String trocarMinhaSenha(String atual, String nova) {
        if (usuarioLogado == null) return "Nenhum usuário logado.";
        if (!verificarSenha(atual)) return "A senha atual está errada.";
        if (nova == null || nova.length() < 6) return "A nova senha precisa ter pelo menos 6 caracteres.";
        if (nova.equals(atual)) return "A nova senha deve ser diferente da atual.";
        if (Senhas.fraca(nova, usuarioLogado.getLogin()))
            return "Essa senha é fácil demais de adivinhar (ex.: 123456, admin, senha ou o próprio login). Escolha outra.";
        if (!alterarSenha(usuarioLogado.getLogin(), nova)) return "Não foi possível salvar a nova senha.";
        senhaFraca = false;
        return null;
    }

    /** true se quem acabou de entrar precisa trocar a senha (a atual é fraca demais). */
    public boolean precisaTrocarSenha() { return usuarioLogado != null && senhaFraca; }

    /**
     * Troca obrigatória logo depois do login com senha fraca (não pede a senha atual:
     * a pessoa acabou de digitá-la). Retorna null se deu certo, ou a mensagem de erro.
     */
    public String definirSenhaNova(String nova, String repetida) {
        if (usuarioLogado == null) return "Nenhum usuário logado.";
        if (nova == null || nova.length() < 6) return "A nova senha precisa ter pelo menos 6 caracteres.";
        if (!nova.equals(repetida)) return "As duas senhas não são iguais. Digite de novo.";
        if (Senhas.conferir(nova, usuarioLogado.getSenha())) return "A nova senha deve ser diferente da atual.";
        if (Senhas.fraca(nova, usuarioLogado.getLogin()))
            return "Essa senha é fácil demais de adivinhar (ex.: 123456, admin, senha ou o próprio login). Escolha outra.";
        if (!alterarSenha(usuarioLogado.getLogin(), nova)) return "Não foi possível salvar a nova senha. Confira a internet.";
        senhaFraca = false;
        return null;
    }

    public boolean alterarSenha(String login, String novaSenha) {
        String codificada = Senhas.codificar(novaSenha);
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.createMutationQuery(
                    "UPDATE Usuario u SET u.senha = :senha WHERE u.login = :login")
                    .setParameter("senha", codificada)
                    .setParameter("login", login)
                    .executeUpdate();
            session.getTransaction().commit(); Cache.limpar();
            if (usuarioLogado != null && login.equals(usuarioLogado.getLogin())) usuarioLogado.setSenha(codificada);
            return true;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    public List<Usuario> listarUsuarios() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM Usuario", Usuario.class).list();
        } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
    }

    public boolean desativarUsuario(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Usuario u = session.get(Usuario.class, id);
            if (u != null) {
                u.setAtivo(false);
                session.merge(u);
                session.getTransaction().commit(); Cache.limpar();
                return true;
            }
            return false;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    public void setFazendaAtiva(Fazenda f) { this.fazendaAtiva = f; }
    public Fazenda getFazendaAtiva()        { return fazendaAtiva; }

    public void logout() { usuarioLogado = null; fazendaAtiva = null; senhaFraca = false; }
    public boolean isLogado()         { return usuarioLogado != null; }
    public String getUsuarioLogado()  { return usuarioLogado != null ? usuarioLogado.getLogin() : null; }
    public Usuario getUsuarioAtual()  { return usuarioLogado; }
    public boolean isAdmin()          { return usuarioLogado != null && usuarioLogado.isAdmin(); }
}
