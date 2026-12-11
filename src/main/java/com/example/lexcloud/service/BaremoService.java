package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.BaremoRequestDTO;
import com.example.lexcloud.dto.request.BaremoTramoRequestDTO;
import com.example.lexcloud.dto.response.BaremoResponseDTO;
import com.example.lexcloud.dto.response.BaremoTramoResponseDTO;
import com.example.lexcloud.dto.response.LiquidacionResponseDTO;

import java.math.BigDecimal;
import java.util.List;

public interface BaremoService {

    List<BaremoResponseDTO> listarBaremos();

    BaremoResponseDTO buscarBaremoPorId(Integer id);

    BaremoResponseDTO crearBaremo(BaremoRequestDTO request);

    BaremoResponseDTO actualizarBaremo(Integer id, BaremoRequestDTO request);

    void eliminarBaremo(Integer id);

    BaremoTramoResponseDTO crearTramo(Integer idBaremo, BaremoTramoRequestDTO request);

    BaremoTramoResponseDTO actualizarTramo(Integer idBaremo, Integer idTramo,
                                           BaremoTramoRequestDTO request);

    void eliminarTramo(Integer idBaremo, Integer idTramo);

    /**
     * Liquidación de un caso para una cuantía dada. La cuantía NO vive en
     * la entidad Caso (no hay columna de cuantía): se recibe por parámetro
     * en cada consulta. El acceso al caso se verifica antes de calcular
     * (404 neutro sin acceso, como el resto de operaciones sobre casos).
     */
    LiquidacionResponseDTO calcularLiquidacionPorCaso(Integer idCaso, BigDecimal cuantia);
}
