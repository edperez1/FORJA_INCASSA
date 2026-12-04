package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.ClaseCentro;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.MaquinaRepositorio;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoAlias;
import ni.com.incasa.pesaje.catalogo.ProductoAliasRepositorio;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.catalogo.TipoProductoRepositorio;
import ni.com.incasa.pesaje.catalogo.UnidadMedida;
import ni.com.incasa.pesaje.catalogo.UnidadMedidaRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.Catalogo;
import ni.com.incasa.pesaje.kardex.KardexDtos.CentroDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.CentroPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.Codigo;
import ni.com.incasa.pesaje.kardex.KardexDtos.Configuracion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MaquinaDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MaquinaPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProductoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProductoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.UnidadDto;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Catálogo contable del KARDEX: centros de costo (sobre `area`), productos
 * (sobre `producto`), máquinas, tipos y unidades con factor a kg. También
 * arma la vista en memoria que usan la importación y los reportes.
 */
@Service
public class CatalogoKardexServicio {

    private final AreaRepositorio areas;
    private final ProductoRepositorio productos;
    private final ProductoAliasRepositorio alias;
    private final MaquinaRepositorio maquinas;
    private final TipoProductoRepositorio tipos;
    private final UnidadMedidaRepositorio unidades;
    private final Auditor auditor;
    private final boolean certificadoAutomatico;
    private final double zincTeorico;
    private final double mermaMaxima;

    public CatalogoKardexServicio(AreaRepositorio areas, ProductoRepositorio productos, ProductoAliasRepositorio alias,
                                  MaquinaRepositorio maquinas, TipoProductoRepositorio tipos,
                                  UnidadMedidaRepositorio unidades, Auditor auditor,
                                  @Value("${incasa.certificados.generacion-automatica:false}") boolean certificadoAutomatico,
                                  @Value("${incasa.kardex.zinc-teorico-kg-t:13}") double zincTeorico,
                                  @Value("${incasa.produccion.merma-maxima-pct:2}") double mermaMaxima) {
        this.areas = areas;
        this.productos = productos;
        this.alias = alias;
        this.maquinas = maquinas;
        this.tipos = tipos;
        this.unidades = unidades;
        this.auditor = auditor;
        this.certificadoAutomatico = certificadoAutomatico;
        this.zincTeorico = zincTeorico;
        this.mermaMaxima = mermaMaxima;
    }

    public Configuracion configuracion() {
        return new Configuracion(certificadoAutomatico, zincTeorico, mermaMaxima);
    }

    public double zincTeorico() { return zincTeorico; }

    /* ====================================================================
     *  Lectura
     * ==================================================================*/

    @Transactional(readOnly = true)
    public Catalogo catalogo() {
        List<CentroDto> centros = areas.findAllByOrderByNombreAsc().stream()
                .sorted(Comparator.comparing((Area a) -> a.getAbreviatura() == null ? 1 : 0)
                        .thenComparing(a -> orden(a.getCodigoContable()))
                        .thenComparing(Area::getNombre))
                .map(CentroDto::de).toList();
        List<ProductoDto> prods = productos.todosConFamilia().stream().map(ProductoDto::de).toList();
        List<Codigo> tp = tipos.findAllByOrderByCodigoAsc().stream().map(t -> new Codigo(t.getCodigo(), t.getNombre())).toList();
        List<MaquinaDto> mq = maquinas.todas().stream().map(MaquinaDto::de).toList();
        List<UnidadDto> un = unidades.findAllByOrderByNombreAsc().stream().map(UnidadDto::de).toList();
        List<Codigo> tm = Arrays.stream(TipoMovimiento.values()).map(t -> new Codigo(t.name(), t.nombre())).toList();
        return new Catalogo(centros, prods, tp, mq, un, tm, configuracion());
    }

    /** «15.10» se ordena después de «15.9». */
    private static double orden(String codigo) {
        if (codigo == null) return Double.MAX_VALUE;
        String[] p = codigo.split("\\.");
        try {
            double base = Double.parseDouble(p[0]);
            return p.length > 1 ? base + Double.parseDouble(p[1]) / 1000 : base;
        } catch (NumberFormatException e) {
            return Double.MAX_VALUE;
        }
    }

    /** Vista en memoria del catálogo para importar y calcular. */
    @Transactional(readOnly = true)
    public Vista vista() {
        Map<Long, Area> porId = new HashMap<>();
        Map<String, Long> porAbrev = new HashMap<>();
        Map<String, Long> porCodigo = new HashMap<>();
        Set<Long> bodegas = new HashSet<>();
        List<Area> lista = areas.findAll();
        lista.sort(Comparator.comparing(Area::getId));
        for (Area a : lista) {
            porId.put(a.getId(), a);
            if (a.getAbreviatura() != null) porAbrev.putIfAbsent(a.getAbreviatura().toUpperCase(Locale.ROOT), a.getId());
            if (a.getCodigoContable() != null) porCodigo.putIfAbsent(a.getCodigoContable(), a.getId());
            if (a.claseCentro() == ClaseCentro.BODEGA) bodegas.add(a.getId());
        }
        Map<String, Long> porIdKardex = new HashMap<>();
        Map<Long, Producto> prods = new HashMap<>();
        for (Producto p : productos.todosConFamilia()) {
            prods.put(p.getId(), p);
            if (p.getIdKardex() != null) porIdKardex.putIfAbsent(p.getIdKardex().toUpperCase(Locale.ROOT), p.getId());
        }
        Map<String, Long[]> als = new HashMap<>();
        for (ProductoAlias a : alias.todos()) {
            als.put(a.getAlias().toUpperCase(Locale.ROOT),
                    new Long[]{a.getProducto().getId(), a.getArea() == null ? null : a.getArea().getId()});
        }
        Map<String, Long> maqs = new HashMap<>();
        for (Maquina m : maquinas.todas()) maqs.put(m.getArea().getId() + "|" + m.getCodigo().toUpperCase(Locale.ROOT), m.getId());
        return new Vista(porId, porAbrev, porCodigo, bodegas, porIdKardex, prods, als, maqs);
    }

    /** Catálogo resuelto en memoria (también implementa lo que pide {@link ResolutorKardex}). */
    public record Vista(Map<Long, Area> areas, Map<String, Long> porAbreviatura, Map<String, Long> porCodigo,
                        Set<Long> bodegas, Map<String, Long> porIdKardex, Map<Long, Producto> productos,
                        Map<String, Long[]> alias, Map<String, Long> maquinas) implements ResolutorKardex.Catalogo {
        @Override public Long productoPorIdKardex(String id) { return porIdKardex.get(id.toUpperCase(Locale.ROOT)); }
        @Override public Long productoPorAlias(String a) { Long[] v = alias.get(a.toUpperCase(Locale.ROOT)); return v == null ? null : v[0]; }
        @Override public Long areaDeAlias(String a) { Long[] v = alias.get(a.toUpperCase(Locale.ROOT)); return v == null ? null : v[1]; }
        @Override public Long areaPorAbreviatura(String a) { return porAbreviatura.get(a.toUpperCase(Locale.ROOT)); }
        @Override public Long areaPorCodigo(String c) { return porCodigo.get(c); }
        @Override public boolean esBodega(Long id) { return id != null && bodegas.contains(id); }
        @Override public Long maquina(Long areaId, String codigo) { return maquinas.get(areaId + "|" + codigo.toUpperCase(Locale.ROOT)); }

        public String etiqueta(Long areaId) {
            Area a = areaId == null ? null : areas.get(areaId);
            return a == null ? null : a.etiqueta();
        }
        public Long sem() { return porAbreviatura.get("SEM"); }
        /** Planta física que agrupa al centro (o el propio centro). */
        public Long grupo(Long areaId) {
            Area a = areas.get(areaId);
            return a == null || a.getPlantaId() == null ? areaId : a.getPlantaId();
        }
    }

    /* ====================================================================
     *  Productos
     * ==================================================================*/

    @Transactional
    public ProductoDto crearProducto(SesionActual s, ProductoPeticion p) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        Producto e = new Producto();
        aplicar(e, p, null);
        e = productos.saveAndFlush(e);
        auditor.anotar(s.usuario(), "ALTA_PRODUCTO_KARDEX", "producto", e.getId(), e.etiqueta());
        return ProductoDto.de(e);
    }

    @Transactional
    public ProductoDto editarProducto(SesionActual s, Long id, ProductoPeticion p) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        Producto e = productos.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El producto"));
        aplicar(e, p, id);
        auditor.anotar(s.usuario(), "EDICION_PRODUCTO_KARDEX", "producto", id,
                e.etiqueta() + (e.isActivo() ? "" : " · desactivado"));
        return ProductoDto.de(e);
    }

    private void aplicar(Producto e, ProductoPeticion p, Long id) {
        String nombre = p.nombre().trim();
        boolean ocupado = id == null ? productos.existsByNombreIgnoreCase(nombre)
                                     : productos.existsByNombreIgnoreCaseAndIdNot(nombre, id);
        if (ocupado) throw ApiExcepcion.validacion("nombre", "Ya existe un producto con esa descripción");
        String idK = Texto.opcional(p.idKardex());
        if (idK != null) {
            idK = idK.toUpperCase(Locale.ROOT);
            boolean repetido = id == null ? productos.existsByIdKardexIgnoreCase(idK)
                                          : productos.existsByIdKardexIgnoreCaseAndIdNot(idK, id);
            if (repetido) throw ApiExcepcion.validacion("idKardex", "Ya existe un producto con el Id KARDEX «" + idK + "»");
            if (idK.startsWith("SEM")) {
                throw ApiExcepcion.validacion("idKardex",
                        "Los Id «SEM…» no son productos: son el mismo producto saliendo de la bodega SEM");
            }
        }
        String codigo = Texto.opcional(p.codigoContable());
        if (codigo != null && !codigo.matches("\\d{2}-\\d{2}-\\d{4}(\\.\\d+)?")) {
            throw ApiExcepcion.validacion("codigoContable", "El código contable tiene la forma CC-TT-NNNN (p. ej. 02-02-0052)");
        }
        String tipo = Texto.opcional(p.tipoProducto());
        if (tipo != null && !tipos.existsById(tipo)) throw ApiExcepcion.validacion("tipoProducto", "Tipo de producto desconocido");
        if (tipo == null && codigo != null) tipo = codigo.substring(3, 5);
        if (tipo != null && !tipos.existsById(tipo)) tipo = null;

        e.setNombre(nombre);
        e.setIdKardex(idK);
        e.setCodigoContable(codigo);
        e.setFamilia(p.familiaId() == null ? null : areas.findById(p.familiaId())
                .orElseThrow(() -> ApiExcepcion.validacion("familiaId", "La familia elegida no existe")));
        e.setTipoProducto(tipo);
        e.setCalibre(Texto.opcional(p.calibre()));
        e.setSae(Texto.opcional(p.sae()));
        UnidadMedida u = p.unidadId() == null ? null : unidades.findById(p.unidadId())
                .orElseThrow(() -> ApiExcepcion.validacion("unidadId", "La unidad elegida no existe"));
        e.setUnidad(u);
        e.setKgPorUnidad(p.kgPorUnidad() == null ? null : p.kgPorUnidad().setScale(4, RoundingMode.HALF_UP));
        e.setNumeroKardex(p.numeroKardex());
        e.setObservaciones(Texto.opcional(p.observaciones()));
        if (p.activo() != null) e.setActivo(p.activo());
    }

    /* ====================================================================
     *  Centros de costo
     * ==================================================================*/

    @Transactional
    public CentroDto crearCentro(SesionActual s, CentroPeticion p) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        Area a = new Area();
        aplicar(a, p, null);
        a = areas.saveAndFlush(a);
        auditor.anotar(s.usuario(), "ALTA_CENTRO", "area", a.getId(), a.etiqueta());
        return CentroDto.de(a);
    }

    @Transactional
    public CentroDto editarCentro(SesionActual s, Long id, CentroPeticion p) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        Area a = areas.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El centro"));
        aplicar(a, p, id);
        auditor.anotar(s.usuario(), "EDICION_CENTRO", "area", id, a.etiqueta() + (a.isActivo() ? "" : " · desactivado"));
        return CentroDto.de(a);
    }

    private void aplicar(Area a, CentroPeticion p, Long id) {
        String nombre = p.nombre().trim();
        boolean ocupado = id == null ? areas.existsByNombreIgnoreCase(nombre) : areas.existsByNombreIgnoreCaseAndIdNot(nombre, id);
        if (ocupado) throw ApiExcepcion.validacion("nombre", "Ya existe un área con ese nombre");
        String abrev = p.abreviatura().trim().toUpperCase(Locale.ROOT);
        if (!abrev.matches("[A-Z0-9]{2,8}")) throw ApiExcepcion.validacion("abreviatura", "Usa de 2 a 8 letras o dígitos (TRE, GAL…)");
        boolean repetida = id == null ? areas.existsByAbreviaturaIgnoreCase(abrev) : areas.existsByAbreviaturaIgnoreCaseAndIdNot(abrev, id);
        if (repetida) throw ApiExcepcion.validacion("abreviatura", "Ya existe un centro con la abreviatura «" + abrev + "»");
        ClaseCentro clase = ClaseCentro.desde(p.clase());
        if (clase == null) throw ApiExcepcion.validacion("clase", "Clase desconocida");
        a.setNombre(nombre);
        a.setAbreviatura(abrev);
        a.setCodigoContable(Texto.opcional(p.codigoContable()));
        a.setClase(clase.name());
        if (p.plantaId() != null) {
            if (p.plantaId().equals(id)) throw ApiExcepcion.validacion("plantaId", "Un centro no puede agruparse en sí mismo");
            Area padre = areas.findById(p.plantaId()).orElseThrow(() -> ApiExcepcion.validacion("plantaId", "La planta elegida no existe"));
            if (padre.claseCentro() != ClaseCentro.PLANTA) throw ApiExcepcion.validacion("plantaId", "Debe ser una planta");
            if (padre.getPlantaId() != null) throw ApiExcepcion.validacion("plantaId", "Esa planta ya se agrupa en otra");
        }
        a.setPlantaId(p.plantaId());
        a.setObservaciones(Texto.opcional(p.observaciones()));
        if (p.activo() != null) a.setActivo(p.activo());
    }

    /* ====================================================================
     *  Máquinas
     * ==================================================================*/

    @Transactional
    public MaquinaDto guardarMaquina(SesionActual s, Long id, MaquinaPeticion p) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        Area area = areas.findById(p.areaId()).orElseThrow(() -> ApiExcepcion.validacion("areaId", "La planta elegida no existe"));
        if (area.claseCentro() != ClaseCentro.PLANTA) throw ApiExcepcion.validacion("areaId", "Las máquinas pertenecen a una planta");
        String codigo = p.codigo().trim().toUpperCase(Locale.ROOT);
        Maquina m = id == null ? new Maquina() : maquinas.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("La máquina"));
        boolean repetida = id == null ? maquinas.findByAreaIdAndCodigoIgnoreCase(area.getId(), codigo).isPresent()
                                      : maquinas.existsByAreaIdAndCodigoIgnoreCaseAndIdNot(area.getId(), codigo, id);
        if (repetida) throw ApiExcepcion.validacion("codigo", "Esa planta ya tiene la máquina «" + codigo + "»");
        m.setCodigo(codigo);
        m.setArea(area);
        m.setDescripcion(Texto.opcional(p.descripcion()));
        if (p.activa() != null) m.setActiva(p.activa());
        m = maquinas.saveAndFlush(m);
        auditor.anotar(s.usuario(), id == null ? "ALTA_MAQUINA" : "EDICION_MAQUINA", "maquina", m.getId(),
                area.getAbreviatura() + " · " + codigo + (m.isActiva() ? "" : " · desactivada"));
        return MaquinaDto.de(m);
    }
}
