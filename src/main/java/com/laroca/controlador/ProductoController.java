package com.laroca.controlador;

import com.laroca.dao.CategoriaDAO;
import com.laroca.dao.ProductoDAO;
import com.laroca.dao.UnidadMedidaDAO;
import com.laroca.modelo.Categoria;
import com.laroca.modelo.Estados;
import com.laroca.modelo.Producto;
import com.laroca.modelo.Sesion;
import com.laroca.modelo.UnidadMedida;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.util.StringConverter;

public class ProductoController {

    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("99999999.99");

    @FXML
    private TableView<Producto> tablaProductos;

    @FXML
    private TableColumn<Producto, String> columnaCodigo;

    @FXML
    private TableColumn<Producto, String> columnaNombre;

    @FXML
    private TableColumn<Producto, String> columnaCategoria;

    @FXML
    private TableColumn<Producto, String> columnaUnidad;

    @FXML
    private TableColumn<Producto, String> columnaPrecio;

    @FXML
    private TableColumn<Producto, Integer> columnaExistencia;

    @FXML
    private TableColumn<Producto, String> columnaEstado;

    @FXML
    private TextField txtCodigo;

    @FXML
    private TextField txtNombre;

    @FXML
    private ComboBox<Categoria> cmbCategoria;

    @FXML
    private ComboBox<UnidadMedida> cmbUnidad;

    @FXML
    private TextField txtPrecio;

    @FXML
    private TextField txtPuntoReorden;

    @FXML
    private TextField txtEstado;

    @FXML
    private Button btnNuevo;

    @FXML
    private Button btnEliminar;

    @FXML
    private Button btnGuardar;

    @FXML
    private Button btnCancelar;

    @FXML
    private CheckBox chkMostrarInactivos;

    @FXML
    private Label lblFecha;

    @FXML
    private Label lblRegistros;

    private final ProductoDAO dao = new ProductoDAO();

    private final CategoriaDAO categoriaDao = new CategoriaDAO();

    private final UnidadMedidaDAO unidadDao = new UnidadMedidaDAO();

    private Producto productoSeleccionado;

    private boolean modoEdicion = false;

    @FXML
    public void initialize() {

        // Verificar que el usuario tenga permiso para administrar productos.
        if (!Navegacion.verificarPermiso(tablaProductos, "PRODUCTOS")) {
            return;
        }

        lblFecha.setText(
                LocalDate.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy")));

        columnaCodigo.setCellValueFactory(
                new PropertyValueFactory<>("codigoBarras"));

        columnaNombre.setCellValueFactory(
                new PropertyValueFactory<>("nombre"));

        columnaCategoria.setCellValueFactory(
                new PropertyValueFactory<>("nombreCategoria"));

        columnaUnidad.setCellValueFactory(
                new PropertyValueFactory<>("nombreUnidad"));

        columnaPrecio.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(Formato.dinero(c.getValue().getPrecio())));

        columnaExistencia.setCellValueFactory(
                new PropertyValueFactory<>("existencia"));

        columnaEstado.setCellValueFactory(
                new PropertyValueFactory<>("estado"));

        // Los ComboBox muestran el nombre de cada objeto.
        cmbCategoria.setConverter(new StringConverter<Categoria>() {
            @Override
            public String toString(Categoria categoria) {
                return categoria == null ? "" : categoria.getNombre();
            }

            @Override
            public Categoria fromString(String texto) {
                return null;
            }
        });

        cmbUnidad.setConverter(new StringConverter<UnidadMedida>() {
            @Override
            public String toString(UnidadMedida unidad) {
                return unidad == null ? "" : unidad.getNombre();
            }

            @Override
            public UnidadMedida fromString(String texto) {
                return null;
            }
        });

        cargarCategorias();
        cargarUnidades();
        cargarProductos();

        // Código de barras: únicamente números, máximo 50 dígitos.
        txtCodigo.textProperty().addListener(
                (observable, anterior, actual) -> {

                    if (!actual.matches("\\d{0,50}")) {
                        txtCodigo.setText(anterior);
                        return;
                    }

                    actualizarEstadoGuardar();
                });

        // El lector USB funciona como teclado y envía Enter al terminar.
        // En modo Nuevo, se consulta el código completo y se muestran los
        // datos del producto si ya está registrado.
        txtCodigo.setOnAction(event -> buscarCodigoEscaneado());

        // Nombre del producto: máximo 50 caracteres.
        txtNombre.textProperty().addListener(
                (observable, anterior, actual) -> {

                    if (actual.length() > 50) {
                        txtNombre.setText(anterior);
                        return;
                    }

                    actualizarEstadoGuardar();
                });

        // Precio: únicamente números y hasta dos decimales.
        txtPrecio.textProperty().addListener(
                (observable, anterior, actual) -> {

                    if (!actual.matches("\\d*(\\.\\d{0,2})?")) {
                        txtPrecio.setText(anterior);
                        return;
                    }

                    actualizarEstadoGuardar();
                });

        // Punto de reorden: únicamente números enteros no negativos.
        // Se limita a 10 dígitos y después se valida el rango de int.
        txtPuntoReorden.textProperty().addListener(
                (observable, anterior, actual) -> {

                    if (!actual.matches("\\d{0,10}")) {
                        txtPuntoReorden.setText(anterior);
                        return;
                    }

                    actualizarEstadoGuardar();
                });

        // Categoría obligatoria.
        cmbCategoria.valueProperty().addListener(
                (observable, anterior, actual) -> actualizarEstadoGuardar());

        // Unidad de medida obligatoria.
        cmbUnidad.valueProperty().addListener(
                (observable, anterior, actual) -> actualizarEstadoGuardar());

        tablaProductos.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, anterior, actual) -> {

                    if (actual != null) {
                        productoSeleccionado = actual;

                        mostrarProducto(actual);

                        if (chkMostrarInactivos.isSelected()) {
                            // Los productos inactivos solo se consultan.
                            modoEdicion = false;
                            bloquearFormulario(true);
                            btnCancelar.setDisable(false);
                        } else {
                            modoEdicion = true;
                            bloquearFormulario(false);
                        }

                        btnEliminar.setDisable(false);
                    } else {
                        btnEliminar.setDisable(true);
                    }
                });

        btnEliminar.setDisable(true);

        bloquearFormulario(true);
    }

    /**
     * Atiende el Enter enviado por el lector de códigos de barras.
     * Si el código ya existe, carga sus datos y bloquea el formulario para
     * impedir que se registre un segundo producto con el mismo código.
     * Si no existe, deja el código capturado para continuar con el alta.
     */
    private void buscarCodigoEscaneado() {

        // Esta búsqueda automática aplica al alta de productos, no a la edición.
        if (modoEdicion || txtCodigo.isDisabled()) {
            return;
        }

        String codigo = txtCodigo.getText() == null
                ? "" : txtCodigo.getText().trim();

        if (codigo.isEmpty()) {
            return;
        }

        if (!codigo.matches("\\d{1,50}")) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Código no válido",
                    "El código de barras solo puede contener números y tener hasta 50 dígitos.");
            txtCodigo.requestFocus();
            txtCodigo.selectAll();
            return;
        }

        Producto existente = dao.listar().stream()
                .filter(producto -> producto.getCodigoBarras() != null
                        && producto.getCodigoBarras().trim().equalsIgnoreCase(codigo))
                .findFirst()
                .orElse(null);

        if (existente == null) {
            // Código nuevo: se conserva y se continúa capturando el producto.
            txtNombre.requestFocus();
            return;
        }

        // Cargar toda la información del producto encontrado.
        productoSeleccionado = existente;
        mostrarProducto(existente);

        // No se entra en modo edición: el objetivo es informar que ya existe,
        // no permitir guardar otro registro con el mismo código.
        modoEdicion = false;
        bloquearFormulario(true);
        btnEliminar.setDisable(true);

        mostrarAlerta(
                Alert.AlertType.WARNING,
                "Producto ya registrado",
                "Este código de barras ya pertenece a un producto existente.\n\n"
                        + "Se muestran sus datos para que puedas identificarlo.\n"
                        + "No es posible registrar otro producto con el mismo código.");
    }

    private void actualizarEstadoGuardar() {
        // Con el formulario bloqueado no se puede guardar.
        if (txtCodigo.isDisabled()) {
            btnGuardar.setDisable(true);
            return;
        }

        String codigo = txtCodigo.getText().trim();
        String nombre = txtNombre.getText().trim();
        String textoPrecio = txtPrecio.getText().trim();
        String textoPuntoReorden = txtPuntoReorden.getText().trim();

        Categoria categoria = cmbCategoria.getValue();
        UnidadMedida unidad = cmbUnidad.getValue();

        boolean codigoValido = codigo.matches("\\d{1,50}");

        boolean nombreValido = !nombre.isEmpty()
                && nombre.length() <= 50;

        boolean categoriaValida = categoria != null;

        boolean unidadValida = unidad != null;

        boolean precioValido = false;

        try {
            BigDecimal precio = new BigDecimal(textoPrecio);

            precioValido = textoPrecio.matches("\\d+(\\.\\d{1,2})?")
                    && precio.compareTo(BigDecimal.ZERO) > 0
                    && precio.compareTo(PRECIO_MAXIMO) <= 0;

        } catch (NumberFormatException e) {
            precioValido = false;
        }

        boolean puntoReordenValido = false;

        try {
            int puntoReorden = Integer.parseInt(textoPuntoReorden);
            puntoReordenValido = puntoReorden >= 0;
        } catch (NumberFormatException e) {
            puntoReordenValido = false;
        }

        boolean formularioValido = codigoValido
                && nombreValido
                && categoriaValida
                && unidadValida
                && precioValido
                && puntoReordenValido;

        btnGuardar.setDisable(!formularioValido);
    }

    // Muestra solo los activos o solo los inactivos, según la casilla.
    private void cargarProductos() {
        boolean inactivos = chkMostrarInactivos.isSelected();

        ObservableList<Producto> lista = FXCollections.observableArrayList();

        for (Producto producto : dao.listar()) {
            if (Estados.esActivo(producto.getEstado()) != inactivos) {
                lista.add(producto);
            }
        }

        tablaProductos.setItems(lista);

        int total = lista.size();

        lblRegistros.setText(
                total + (total == 1
                        ? (inactivos ? " producto inactivo" : " producto activo")
                        : (inactivos ? " productos inactivos" : " productos activos")));
    }

    // Solo se ofrecen las categorías activas.
    private void cargarCategorias() {
        ObservableList<Categoria> lista = FXCollections.observableArrayList();

        for (Categoria categoria : categoriaDao.listar()) {
            if (Estados.esActivo(categoria.getEstado())) {
                lista.add(categoria);
            }
        }

        cmbCategoria.setItems(lista);
    }

    // Solo se ofrecen las unidades activas.
    private void cargarUnidades() {
        ObservableList<UnidadMedida> lista = FXCollections.observableArrayList();

        for (UnidadMedida unidad : unidadDao.listar()) {
            if (Estados.esActivo(unidad.getEstado())) {
                lista.add(unidad);
            }
        }

        cmbUnidad.setItems(lista);
    }

    private void mostrarProducto(Producto producto) {
        txtCodigo.setText(Objects.toString(producto.getCodigoBarras(), ""));
        txtNombre.setText(Objects.toString(producto.getNombre(), ""));
        txtPrecio.setText(Objects.toString(producto.getPrecio(), ""));
        txtPuntoReorden.setText(String.valueOf(producto.getPuntoReorden()));
        txtEstado.setText(Estados.mostrar(producto.getEstado()));

        seleccionarCategoria(producto.getIdCategoria(), producto.getNombreCategoria());
        seleccionarUnidad(producto.getIdUnidad(), producto.getNombreUnidad());
    }

    // Si la categoría está inactiva no aparece en la lista,
    // así que se muestra con un objeto temporal que no se agrega
    // a las opciones: solo existe como valor actual de este producto
    // y, si se cambia por otra, ya no se puede volver a elegir.
    private void seleccionarCategoria(int id, String nombre) {
        for (Categoria categoria : cmbCategoria.getItems()) {
            if (categoria.getIdCategoria() == id) {
                cmbCategoria.setValue(categoria);
                return;
            }
        }

        cmbCategoria.setValue(new Categoria(id, null, nombre, null));
    }

    // Si la unidad está inactiva no aparece en la lista,
    // así que se muestra con un objeto temporal (igual que la categoría).
    private void seleccionarUnidad(int id, String nombre) {
        for (UnidadMedida unidad : cmbUnidad.getItems()) {
            if (unidad.getIdUnidadMedida() == id) {
                cmbUnidad.setValue(unidad);
                return;
            }
        }

        cmbUnidad.setValue(new UnidadMedida(id, null, null, nombre));
    }

    @FXML
    private void nuevo() {

        if (!Sesion.tienePermiso("PRODUCTOS")) {
            return;
        }

        if (chkMostrarInactivos.isSelected()) {
            return;
        }

        modoEdicion = false;
        productoSeleccionado = null;

        tablaProductos.getSelectionModel().clearSelection();

        limpiarFormulario();
        txtEstado.setText(Estados.ACTIVO);

        bloquearFormulario(false);

        btnEliminar.setDisable(true);

        txtCodigo.requestFocus();
    }

    @FXML
    private void guardar() {

        if (!Sesion.tienePermiso("PRODUCTOS")) {
            return;
        }

        String codigo = txtCodigo.getText().trim();
        String nombre = txtNombre.getText().trim();
        String textoPrecio = txtPrecio.getText().trim();
        String textoPuntoReorden = txtPuntoReorden.getText().trim();

        Categoria categoria = cmbCategoria.getValue();
        UnidadMedida unidad = cmbUnidad.getValue();

        if (codigo.isEmpty()) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Campo obligatorio",
                    "Debes ingresar el código de barras.");
            txtCodigo.requestFocus();
            return;
        }

        if (!codigo.matches("\\d+")) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Código no válido",
                    "El código de barras solo puede contener números.");
            txtCodigo.requestFocus();
            return;
        }

        if (codigo.length() > 50) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Código no válido",
                    "El código de barras no puede tener más de 50 dígitos.");
            txtCodigo.requestFocus();
            return;
        }

        if (nombre.isEmpty()) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Campo obligatorio",
                    "Debes ingresar el nombre del producto.");
            txtNombre.requestFocus();
            return;
        }

        if (nombre.length() > 50) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Nombre no válido",
                    "El nombre del producto no puede tener más de 50 caracteres.");
            txtNombre.requestFocus();
            return;
        }

        if (categoria == null) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Categoría obligatoria",
                    "Selecciona la categoría del producto.");
            return;
        }

        if (unidad == null) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Unidad obligatoria",
                    "Selecciona la unidad de medida del producto.");
            return;
        }

        BigDecimal precio;

        try {
            precio = new BigDecimal(textoPrecio).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Precio no válido",
                    "Debes ingresar un precio numérico.");
            txtPrecio.requestFocus();
            return;
        }

        if (precio.compareTo(BigDecimal.ZERO) <= 0
                || precio.compareTo(PRECIO_MAXIMO) > 0) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Precio no válido",
                    "El precio debe ser mayor a 0 y menor o igual a 99,999,999.99.");
            txtPrecio.requestFocus();
            return;
        }

        int puntoReorden;

        try {
            puntoReorden = Integer.parseInt(textoPuntoReorden);

            if (puntoReorden < 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Punto de reorden no válido",
                    "El punto de reorden debe ser un número entero mayor o igual a 0.");
            txtPuntoReorden.requestFocus();
            return;
        }

        int idExcluir = 0;

        if (modoEdicion && productoSeleccionado != null) {
            idExcluir = productoSeleccionado.getIdProducto();
        }

        // Se compara contra todos los productos, activos e inactivos.
        if (dao.existeCodigoBarras(codigo, idExcluir)) {
            if (dao.existeCodigoBarrasInactivo(codigo, idExcluir)) {
                mostrarAlerta(
                        Alert.AlertType.WARNING,
                        "Producto inactivo",
                        "Ya existe un producto con ese código de barras, pero está inactivo. "
                                + "Puedes reactivarlo desde \"Mostrar inactivos\".");
            } else {
                mostrarAlerta(
                        Alert.AlertType.WARNING,
                        "Código duplicado",
                        "Ya existe un producto con ese código de barras. Escribe un código diferente.");
            }

            txtCodigo.requestFocus();
            return;
        }

        if (modoEdicion) {
            if (productoSeleccionado == null) {
                mostrarAlerta(
                        Alert.AlertType.WARNING,
                        "Sin selección",
                        "Selecciona un producto para editar.");
                return;
            }

            productoSeleccionado.setCodigoBarras(codigo);
            productoSeleccionado.setNombre(nombre);
            productoSeleccionado.setIdCategoria(categoria.getIdCategoria());
            productoSeleccionado.setIdUnidad(unidad.getIdUnidadMedida());
            productoSeleccionado.setPrecio(precio);
            productoSeleccionado.setPuntoReorden(puntoReorden);

            if (dao.actualizar(productoSeleccionado)) {
                finalizarOperacion();

                mostrarAlerta(
                        Alert.AlertType.INFORMATION,
                        "Actualización exitosa",
                        "El producto se actualizó correctamente.");
            } else {
                mostrarAlerta(
                        Alert.AlertType.ERROR,
                        "Error",
                        "No se pudo actualizar el producto.");
            }

        } else {
            int id = dao.obtenerSiguienteId();

            if (id <= 0) {
                mostrarAlerta(
                        Alert.AlertType.ERROR,
                        "Error",
                        "No se pudo obtener el ID del producto.");
                return;
            }

            Producto producto = new Producto(id, unidad.getIdUnidadMedida(),
                    categoria.getIdCategoria(), codigo, nombre, precio);

            // Todo producto nuevo se registra como Activo.
            producto.setEstado(Estados.ACTIVO);

            // El punto de reorden se guarda con el valor capturado.
            // Por defecto, el formulario proporciona 0.
            producto.setPuntoReorden(puntoReorden);

            if (dao.insertar(producto)) {
                finalizarOperacion();

                mostrarAlerta(
                        Alert.AlertType.INFORMATION,
                        "Registro exitoso",
                        "El producto se registró correctamente.");
            } else {
                mostrarAlerta(
                        Alert.AlertType.ERROR,
                        "Error",
                        "No se pudo registrar el producto.");
            }
        }
    }

    // Elimina (desactiva) o reactiva el producto, según la casilla.
    @FXML
    private void eliminar() {

        if (!Sesion.tienePermiso("PRODUCTOS")) {
            return;
        }

        if (productoSeleccionado == null) {
            return;
        }

        boolean reactivar = chkMostrarInactivos.isSelected();

        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION);

        confirmacion.setTitle(reactivar ? "Reactivar producto" : "Eliminar producto");
        confirmacion.setHeaderText(null);
        confirmacion.setContentText(reactivar
                ? "¿Deseas reactivar el producto \""
                        + productoSeleccionado.getNombre() + "\"?\n\n"
                        + "Volverá a estar activo en el catálogo."
                : "¿Deseas eliminar el producto \""
                        + productoSeleccionado.getNombre() + "\"?\n\n"
                        + "Quedará inactivo y dejará de aparecer en la lista de productos activos.");

        Optional<ButtonType> respuesta = confirmacion.showAndWait();

        if (respuesta.isPresent()
                && respuesta.get() == ButtonType.OK) {

            boolean exito = reactivar
                    ? dao.reactivar(productoSeleccionado.getIdProducto())
                    : dao.desactivar(productoSeleccionado.getIdProducto());

            if (exito) {
                finalizarOperacion();

                mostrarAlerta(
                        Alert.AlertType.INFORMATION,
                        reactivar ? "Reactivación exitosa" : "Eliminación exitosa",
                        reactivar
                                ? "El producto se reactivó correctamente."
                                : "El producto se marcó como inactivo.");
            } else {
                mostrarAlerta(
                        Alert.AlertType.ERROR,
                        "No se pudo cambiar el estado",
                        "No se pudo actualizar el estado del producto.");
            }
        }
    }

    // Cambia entre la lista de activos y la de inactivos.
    @FXML
    private void cambiarMostrarInactivos() {
        boolean inactivos = chkMostrarInactivos.isSelected();

        btnNuevo.setDisable(inactivos);
        btnEliminar.setText(inactivos ? "Reactivar" : "Eliminar");

        finalizarOperacion();
    }

    @FXML
    private void cancelar() {
        finalizarOperacion();
    }

    private void finalizarOperacion() {
        modoEdicion = false;
        productoSeleccionado = null;

        limpiarFormulario();
        bloquearFormulario(true);

        cargarProductos();

        tablaProductos.getSelectionModel().clearSelection();

        btnEliminar.setDisable(true);
    }

    private void limpiarFormulario() {
        txtCodigo.clear();
        txtNombre.clear();
        txtPrecio.clear();
        txtPuntoReorden.setText("0");
        cmbCategoria.setValue(null);
        cmbUnidad.setValue(null);
        txtEstado.clear();
    }

    private void bloquearFormulario(boolean bloquear) {
        txtCodigo.setDisable(bloquear);
        txtNombre.setDisable(bloquear);
        cmbCategoria.setDisable(bloquear);
        cmbUnidad.setDisable(bloquear);
        txtPrecio.setDisable(bloquear);
        txtPuntoReorden.setDisable(bloquear);

        // Guardar siempre empieza deshabilitado.
        btnGuardar.setDisable(true);

        // Cancelar se habilita durante la captura.
        btnCancelar.setDisable(bloquear);

        if (!bloquear) {
            actualizarEstadoGuardar();
        }
    }

    private void mostrarAlerta(
            Alert.AlertType tipo,
            String titulo,
            String mensaje) {

        Alert alerta = new Alert(tipo);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(mensaje);
        alerta.showAndWait();
    }

    @FXML
    private void volverAlMenu() throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/laroca/vista/menu.fxml"));

        Parent vista = loader.load();

        Stage ventanaActual = (Stage) txtNombre.getScene().getWindow();

        Navegacion.mostrar(ventanaActual, vista, Navegacion.TITULO_MENU);
    }
}