package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.CampoRama;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CampoRama_Repository extends JpaRepository<CampoRama, Integer> {

    /** Campos extra sembrados de una rama, en su orden de presentación. */
    List<CampoRama> findByTipoCaso_IdOrderByOrdenAscIdAsc(Integer idTipoCaso);
}
