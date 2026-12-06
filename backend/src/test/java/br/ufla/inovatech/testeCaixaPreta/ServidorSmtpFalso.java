package br.ufla.inovatech.testeCaixaPreta;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;

//servidor SMTP mínimo usado nos testes de caixa-preta: aceita qualquer e-mail, sem autenticação, e guarda as
//mensagens recebidas. Assim os testes conferem o e-mail que a API mandou ao usuário sem um servidor de e-mail real.
public final class ServidorSmtpFalso {

    private static final List<Mensagem> recebidas = new CopyOnWriteArrayList<>();
    private static ServerSocket servidor;

    //mensagem recebida: o remetente e os destinatários do envelope SMTP e o conteúdo bruto (cabeçalhos e corpo).
    public record Mensagem(String de, List<String> para, String conteudo) {

        //interpreta o conteúdo como um e-mail, decodificando assunto e corpo.
        public MimeMessage email() {
            try {
                return new MimeMessage(Session.getInstance(new Properties()),
                        new ByteArrayInputStream(conteudo.getBytes(StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new IllegalStateException("E-mail recebido em formato inválido", e);
            }
        }
    }

    //impede criar instâncias da classe utilitária.
    private ServidorSmtpFalso() {}

    //começa a ouvir numa porta livre do endereço local e retorna a porta.
    public static synchronized int iniciar() throws IOException {
        if (servidor == null) {
            servidor = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
            Thread aceitar = new Thread(ServidorSmtpFalso::aceitarConexoes, "smtp-falso");
            aceitar.setDaemon(true);
            aceitar.start();
        }
        return servidor.getLocalPort();
    }

    //retorna o endereço em que o servidor está ouvindo.
    public static String host() {
        return servidor.getInetAddress().getHostAddress();
    }

    //informa se o servidor foi iniciado (ele não existe quando os testes usam uma API já em execução).
    public static boolean ativo() {
        return servidor != null;
    }

    //para o servidor e descarta as mensagens recebidas.
    public static synchronized void parar() {
        if (servidor != null) {
            try {
                servidor.close();
            } catch (IOException e) {
                // o servidor já estava fechado
            }
            servidor = null;
        }
        recebidas.clear();
    }

    //lista as mensagens já recebidas para o destinatário informado.
    public static List<Mensagem> mensagensPara(String destino) {
        List<Mensagem> mensagens = new ArrayList<>();
        for (Mensagem m : recebidas) {
            if (m.para().contains(destino.toLowerCase(Locale.ROOT))) {
                mensagens.add(m);
            }
        }
        return mensagens;
    }

    //espera até o tempo informado chegar uma mensagem para o destinatário e a retorna, ou null se não chegar.
    public static Mensagem aguardarMensagemPara(String destino, long milissegundos) {
        long limite = System.currentTimeMillis() + milissegundos;
        while (System.currentTimeMillis() < limite) {
            List<Mensagem> mensagens = mensagensPara(destino);
            if (!mensagens.isEmpty()) {
                return mensagens.get(0);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        List<Mensagem> mensagens = mensagensPara(destino);
        return mensagens.isEmpty() ? null : mensagens.get(0);
    }

    //aceita as conexões e atende cada uma numa thread própria.
    private static void aceitarConexoes() {
        ServerSocket atual = servidor;
        while (atual != null && !atual.isClosed()) {
            try {
                Socket conexao = atual.accept();
                Thread atender = new Thread(() -> atender(conexao), "smtp-falso-conexao");
                atender.setDaemon(true);
                atender.start();
            } catch (IOException e) {
                return;
            }
        }
    }

    //conversa com o cliente seguindo os comandos básicos do SMTP e guarda a mensagem recebida no DATA.
    private static void atender(Socket conexao) {
        try (conexao;
             BufferedReader entrada = new BufferedReader(new InputStreamReader(conexao.getInputStream(), StandardCharsets.UTF_8));
             Writer saida = new OutputStreamWriter(conexao.getOutputStream(), StandardCharsets.UTF_8)) {
            responder(saida, "220 smtp-falso pronto");
            String de = null;
            List<String> para = new ArrayList<>();
            String linha;
            while ((linha = entrada.readLine()) != null) {
                String comando = linha.toUpperCase(Locale.ROOT);
                if (comando.startsWith("EHLO") || comando.startsWith("HELO")) {
                    responder(saida, "250 smtp-falso");
                } else if (comando.startsWith("MAIL FROM:")) {
                    de = endereco(linha);
                    para = new ArrayList<>();
                    responder(saida, "250 OK");
                } else if (comando.startsWith("RCPT TO:")) {
                    para.add(endereco(linha));
                    responder(saida, "250 OK");
                } else if (comando.equals("DATA")) {
                    responder(saida, "354 termine com <CRLF>.<CRLF>");
                    StringBuilder conteudo = new StringBuilder();
                    while ((linha = entrada.readLine()) != null && !linha.equals(".")) {
                        conteudo.append(linha.startsWith("..") ? linha.substring(1) : linha).append("\r\n");
                    }
                    recebidas.add(new Mensagem(de, List.copyOf(para), conteudo.toString()));
                    responder(saida, "250 OK");
                } else if (comando.equals("QUIT")) {
                    responder(saida, "221 tchau");
                    return;
                } else {
                    responder(saida, "250 OK");
                }
            }
        } catch (IOException e) {
            // conexão encerrada pelo cliente
        }
    }

    //envia uma linha de resposta ao cliente.
    private static void responder(Writer saida, String resposta) throws IOException {
        saida.write(resposta + "\r\n");
        saida.flush();
    }

    //extrai o endereço entre os sinais de menor e maior de um comando MAIL FROM ou RCPT TO.
    private static String endereco(String linha) {
        int inicio = linha.indexOf('<');
        int fim = linha.indexOf('>');
        String endereco = inicio >= 0 && fim > inicio ? linha.substring(inicio + 1, fim) : linha.substring(linha.indexOf(':') + 1);
        return endereco.trim().toLowerCase(Locale.ROOT);
    }
}
