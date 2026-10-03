package com.loloyta.repository;

import com.loloyta.model.Anulacion;
import com.loloyta.model.enums.TipoDocumentoAnulable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnulacionRepository extends JpaRepository<Anulacion, Long> {

    Optional<Anulacion> findByDocumentoTipoAndDocumentoId(TipoDocumentoAnulable tipo, Long documentoId);

    List<Anulacion> findAllByOrderByFechaDesc();
}
