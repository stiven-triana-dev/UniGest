package com.unigest.usuario;

import java.util.Collection;
import java.util.Objects;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class CuentaSesion extends User {
    private static final long serialVersionUID = 1L;

    private final Long id;
    private volatile String claveVigente;

    CuentaSesion(Usuario usuario, Collection<? extends GrantedAuthority> permisos) {
        super(usuario.getCorreo(), usuario.obtenerClaveHash(), usuario.isActivo(), true, true, true, permisos);
        this.id = usuario.getId();
        this.claveVigente = usuario.obtenerClaveHash();
    }

    boolean sigueVigente(Usuario actual) {
        return actual.isActivo() && Objects.equals(id, actual.getId())
            && claveVigente.equals(actual.obtenerClaveHash());
    }

    void renovar(String claveHash) {
        this.claveVigente = claveHash;
    }

    @Override
    public boolean equals(Object otra) {
        return super.equals(otra);
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
