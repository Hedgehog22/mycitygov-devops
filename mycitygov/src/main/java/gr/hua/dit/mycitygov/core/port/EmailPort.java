package gr.hua.dit.mycitygov.core.port;

public interface EmailPort {
    boolean sendEmail(String to, String subject, String body);
}
