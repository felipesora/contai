package br.com.contai.application.usuario.usecase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio que o teste avança à mão: serve para expirar travamento e janelas de tempo. */
class RelogioAjustavel extends Clock {

    private Instant agora;

    RelogioAjustavel(Instant inicio) {
        this.agora = inicio;
    }

    void avancar(Duration duracao) {
        agora = agora.plus(duracao);
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
