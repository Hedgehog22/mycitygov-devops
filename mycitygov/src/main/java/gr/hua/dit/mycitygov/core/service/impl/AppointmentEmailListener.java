package gr.hua.dit.mycitygov.core.service.impl;

import gr.hua.dit.mycitygov.core.port.EmailPort;
import gr.hua.dit.mycitygov.core.service.event.AppointmentBookedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AppointmentEmailListener {

    private final EmailPort emailPort;

    public AppointmentEmailListener(EmailPort emailPort) {
        this.emailPort = emailPort;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppointmentBooked(AppointmentBookedEvent event) {
        emailPort.sendEmail(
                event.email(), "Your appointment is confirmed",
                "Your appointment is confirmed.\nReference code: " + event.referenceCode());
    }
}
