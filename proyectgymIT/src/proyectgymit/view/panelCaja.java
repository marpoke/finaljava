/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package proyectgymit.view;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import proyectgymit.controler.ClienteC;
import proyectgymit.controler.Transacciones;
import proyectgymit.model.Membresias;
import proyectgymit.model.Pagos;
import proyectgymit.security.Permisos;
import proyectgymit.security.Permisos.Modulo;
import proyectgymit.util.Catalogos;
import proyectgymit.util.Item;
import proyectgymit.util.Ui;

/**
 * Caja única: vende y renueva membresías, cobra visitas o productos sueltos y muestra
 * las membresías y el historial de pagos en dos pestañas.
 * @author mario
 */
public class panelCaja extends javax.swing.JPanel {

    private final Transacciones trx = new Transacciones();
    private final ClienteC clienteC = new ClienteC();
    private List<Item> clientes;          // combo del formulario
    private DefaultTableModel modeloM, modeloP;
    private Integer membresiaSel = null;  // id de la membresía seleccionada en la tabla
    private boolean cargando = false;

    public panelCaja() {
        initComponents();
        proyectgymit.util.Tabla.instalarTodas(this);
        proyectgymit.util.Atajos.formulario(this);
        proyectgymit.util.Validacion.numero(jTextField1, true);
        proyectgymit.util.Validacion.numero(jTextField2, false);
        Ui.alCambiar(jTextField1, this::actualizarCambio);
        Ui.alCambiar(jTextField2, this::actualizarCambio);
        trx.actualizarMembresiasVencidasAutomatico();
        modeloM = Ui.modelo("ID", "ID Cliente", "Cliente", "Plan", "Inicio", "Fin", "Estado");
        jTable1.setModel(modeloM);
        jTable1.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modeloP = Ui.modelo("ID", "ID Cliente", "Cliente", "Concepto", "Monto $", "Método", "Fecha");
        jTable2.setModel(modeloP);
        jTable2.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        clientes = Ui.llenarCombo(jComboBox1, clienteC.listarClientesCombo());
        jComboBox2.setModel(new DefaultComboBoxModel<>(Catalogos.PLANES.keySet().toArray(new String[0])));
        jComboBox3.setModel(new DefaultComboBoxModel<>(Catalogos.METODOS_PAGO));
        jTextField1.setToolTipText("Precio fijo del plan: MENSUAL 300, TRIMESTRAL 500, SEMESTRAL 950, ANUAL 1450.");
        jTextField3.setToolTipText("Escriba un cliente, plan, estado o fecha: la tabla se filtra mientras escribe.");
        jTextField4.setToolTipText("Escriba un cliente, plan, método, monto o fecha: la tabla se filtra mientras escribe.");
        Ui.alCambiar(jTextField3, () -> buscar(jTable1, jTextField3.getText()));
        Ui.alCambiar(jTextField4, () -> buscar(jTable2, jTextField4.getText()));
        proyectgymit.util.Tabla.agregarAccion(jTable2, "Imprimir recibo…", this::imprimirRecibo);
        Ui.alSeleccionar(jTable1, this::cargarMembresia);
        estilizarPestanas();
        jTextField1.setEditable(false);   // precio fijo según el plan
        aplicarPermisos();
        limpiar();
        cargarMembresias();
        cargarPagos(null, null, null);
    }

    /** Pestañas con los colores de la aplicación (independiente del tema de Java). */
    private void estilizarPestanas() {
        jTabbedPane1.setUI(new javax.swing.plaf.basic.BasicTabbedPaneUI() {
            @Override protected void installDefaults() {
                super.installDefaults();
                highlight = lightHighlight = shadow = darkShadow = focus = proyectgymit.util.Paleta.BORDE;
                tabInsets = new java.awt.Insets(6, 18, 6, 18);
                contentBorderInsets = new java.awt.Insets(1, 1, 1, 1);
            }
            @Override protected void paintTabBackground(java.awt.Graphics g, int tp, int i, int x, int y, int w, int h, boolean sel) {
                g.setColor(sel ? proyectgymit.util.Paleta.TARJETA : proyectgymit.util.Paleta.FONDO);
                g.fillRect(x, y, w, h);
            }
            @Override protected void paintTabBorder(java.awt.Graphics g, int tp, int i, int x, int y, int w, int h, boolean sel) {
                g.setColor(proyectgymit.util.Paleta.BORDE);
                g.drawRect(x, y, w - 1, h);
            }
            @Override protected void paintFocusIndicator(java.awt.Graphics g, int tp, java.awt.Rectangle[] r, int i, java.awt.Rectangle ic, java.awt.Rectangle tr, boolean sel) { }
        });
        Runnable colores = () -> {
            for (int i = 0; i < jTabbedPane1.getTabCount(); i++) {
                boolean sel = i == jTabbedPane1.getSelectedIndex();
                jTabbedPane1.setBackgroundAt(i, proyectgymit.util.Paleta.FONDO);
                jTabbedPane1.setForegroundAt(i, sel ? proyectgymit.util.Paleta.TEXTO : proyectgymit.util.Paleta.SUAVE);
            }
        };
        jTabbedPane1.addChangeListener(e -> colores.run());
        colores.run();
    }

    private boolean escribe() {
        return Permisos.puedeEscribir(Modulo.MEMBRESIAS) && Permisos.puedeEscribir(Modulo.PAGOS);
    }

    private void aplicarPermisos() {
        Ui.habilitar(escribe(), jButton1, jButton2, jButton3, jButton4, jButton5, jButton6,
                jComboBox1, jComboBox2, jComboBox3, jDateChooser1, jDateChooser2, jTextField1);
        jButton9.setEnabled(Permisos.puedeEscribir(Modulo.PAGOS));
    }

    // ------------------------------------------------------------------ plan, precio y cambio
    private String plan() { return String.valueOf(jComboBox2.getSelectedItem()); }
    private boolean esEfectivo() { return "EFECTIVO".equals(String.valueOf(jComboBox3.getSelectedItem())); }
    private static String pesos(double v) { return String.format("$%.2f", v); }

    /** Al elegir el plan: precio fijo (monto bloqueado) y fecha final según los días del plan. */
    private void aplicarConcepto() {
        if (cargando) return;
        jTextField1.setText(String.format("%.2f", Catalogos.precio(plan())));
        sugerirFin();
        actualizarCambio();
    }

    private void sugerirFin() {
        if (membresiaSel != null || jDateChooser1.getDate() == null) return;
        Integer dias = Catalogos.PLANES.get(plan());
        if (dias != null) jDateChooser2.setDate(Ui.aDate(Ui.aLocalDate(jDateChooser1.getDate()).plusDays(dias)));
    }

    /** El efectivo recibido solo se habilita con método EFECTIVO. */
    private void actualizarModo() {
        boolean ef = esEfectivo() && escribe();
        jTextField2.setEnabled(ef);
        if (!ef) jTextField2.setText("");
        actualizarCambio();
    }

    private static Double numero(String t) {
        try { return t == null || t.trim().isEmpty() ? null : Double.valueOf(t.trim()); } catch (NumberFormatException e) { return null; }
    }

    /** Cambio = efectivo recibido - monto. */
    private void actualizarCambio() {
        java.awt.Color gris = new java.awt.Color(148, 163, 184);
        if (!esEfectivo()) { jLabel11.setText("—"); jLabel11.setForeground(gris); return; }
        Double rec = numero(jTextField2.getText()), monto = numero(jTextField1.getText());
        if (rec == null || monto == null) { jLabel11.setText(pesos(0)); jLabel11.setForeground(gris); return; }
        double c = rec - monto;
        if (c < 0) { jLabel11.setText("Faltan " + pesos(-c)); jLabel11.setForeground(new java.awt.Color(248, 113, 113)); }
        else { jLabel11.setText(pesos(c)); jLabel11.setForeground(new java.awt.Color(74, 222, 128)); }
    }

    /** Valida el monto y, con efectivo, el dinero recibido. Devuelve el cambio, o null si hay un error (ya mostrado). */
    private Double validarCobro(double monto) {
        if (!esEfectivo()) return 0.0;
        Double rec = numero(jTextField2.getText());
        if (rec == null) { Ui.error(this, "Escriba el efectivo recibido."); return null; }
        if (rec < monto) { Ui.error(this, "El efectivo recibido es menor al total. Faltan " + pesos(monto - rec) + "."); return null; }
        return rec - monto;
    }

    private Double leerMonto() {
        Double v = numero(jTextField1.getText());
        if (v == null || v <= 0) { Ui.error(this, "El monto debe ser un número mayor a cero."); return null; }
        return v;
    }

    private String resumenCobro(double cambio) {
        return esEfectivo() ? "\nCambio a devolver: " + pesos(cambio) : "";
    }

    // ------------------------------------------------------------------ tablas
    private void cargarMembresias() {
        modeloM.setRowCount(0);
        for (Object[] fila : trx.listarMembresiasTabla()) modeloM.addRow(fila);
        buscar(jTable1, jTextField3.getText());
    }

    /** Búsqueda dinámica: deja solo las filas cuyo cliente, plan, estado/método, monto o fecha contienen el texto escrito. */
    private void buscar(javax.swing.JTable t, String texto) {
        if (!(t.getRowSorter() instanceof javax.swing.table.TableRowSorter)) return;
        @SuppressWarnings("unchecked")
        javax.swing.table.TableRowSorter<javax.swing.table.TableModel> s = (javax.swing.table.TableRowSorter<javax.swing.table.TableModel>) t.getRowSorter();
        String q = texto == null ? "" : texto.trim();
        s.setRowFilter(q.isEmpty() ? null : javax.swing.RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(q), 2, 3, 4, 5, 6));
    }

    private void cargarPagos(Integer clienteId, LocalDate desde, LocalDate hasta) {
        modeloP.setRowCount(0);
        for (Object[] fila : trx.listarPagosCaja(clienteId, desde, hasta)) modeloP.addRow(fila);
        buscar(jTable2, jTextField4.getText());
    }

    /** Aplica el rango de fechas (la búsqueda por texto se aplica sola mientras se escribe). */
    private void filtrar() {
        LocalDate d = Ui.aLocalDate(jDateChooser3.getDate());
        LocalDate h = Ui.aLocalDate(jDateChooser4.getDate());
        if (d != null && h != null && h.isBefore(d)) { Ui.error(this, "«Hasta» no puede ser anterior a «Desde»."); return; }
        cargarPagos(null, d, h);
    }

    private void todos() {
        jTextField4.setText("");
        jDateChooser3.setDate(null);
        jDateChooser4.setDate(null);
        cargarPagos(null, null, null);
    }

    private void cargarMembresia() {
        membresiaSel = Ui.idDeFila(jTable1, 0);
        if (membresiaSel == null) return;
        int f = jTable1.getSelectedRow();
        cargando = true;
        Ui.seleccionarPorId(jComboBox1, clientes, Integer.parseInt(String.valueOf(jTable1.getValueAt(f, 1))));
        jComboBox2.setSelectedItem(String.valueOf(jTable1.getValueAt(f, 3)));
        jDateChooser1.setDate(Ui.aDate((LocalDate) jTable1.getValueAt(f, 4)));
        jDateChooser2.setDate(Ui.aDate((LocalDate) jTable1.getValueAt(f, 5)));
        jTextField1.setText(String.format("%.2f", Catalogos.precio(plan())));
        cargando = false;
        jTextField1.setEditable(false);
        jDateChooser1.setEnabled(escribe());
        jDateChooser2.setEnabled(escribe());
        actualizarCambio();
    }

    private void limpiar() {
        jTable1.clearSelection();
        jTable2.clearSelection();
        membresiaSel = null;
        jTextField2.setText("");
        jComboBox2.setSelectedIndex(0);
        jDateChooser1.setDate(new Date());
        aplicarConcepto();
        actualizarModo();
    }

    private void refrescar() {
        limpiar();
        cargarMembresias();
        filtrar();
    }

    // ------------------------------------------------------------------ cobrar
    private int clienteElegido() {
        int id = Ui.idSeleccionado(jComboBox1, clientes);
        if (id < 0) Ui.error(this, "Seleccione un cliente.");
        return id;
    }

    /** Vende un plan: registra la membresía y el pago en una sola transacción. */
    private void cobrar() {
        Permisos.exigirEscritura(Modulo.PAGOS);
        Permisos.exigirEscritura(Modulo.MEMBRESIAS);
        int clienteId = clienteElegido();
        if (clienteId < 0) return;
        Double monto = leerMonto();
        if (monto == null) return;
        LocalDate ini = Ui.aLocalDate(jDateChooser1.getDate());
        LocalDate fin = Ui.aLocalDate(jDateChooser2.getDate());
        if (ini == null || fin == null) { Ui.error(this, "Seleccione la fecha de inicio y la fecha final."); return; }
        if (fin.isBefore(ini)) { Ui.error(this, "La fecha final no puede ser anterior a la de inicio."); return; }
        Membresias vigente = trx.buscarMembresiaActiva(clienteId);
        if (vigente != null && !vigente.getFechaFinal().isBefore(LocalDate.now())
                && !Ui.confirmar(this, "El cliente ya tiene una membresía activa hasta " + vigente.getFechaFinal()
                + ".\nPara extenderla use «Renovar». ¿Vender otra de todos modos?")) return;
        Double cambio = validarCobro(monto);
        if (cambio == null) return;
        Pagos p = new Pagos();
        p.setClienteID(clienteId);
        p.setMonto(monto);
        p.setMetodoPago(String.valueOf(jComboBox3.getSelectedItem()));
        p.setFechaPago(LocalDate.now());
        Membresias m = new Membresias();
        m.setClienteID(clienteId);
        m.setTipoPlan(plan());
        m.setFechaInicio(ini);
        m.setFechaFinal(fin);
        m.setEstado("ACTIVA");
        if (trx.procesarPagoYMembresia(p, m)) { Ui.info(this, "Membresía " + m.getTipoPlan() + " registrada y pago cobrado." + resumenCobro(cambio)); refrescar(); }
        else Ui.error(this, "No se pudo registrar la venta.");
    }

    /** Extiende la membresía seleccionada con el plan elegido y cobra el pago. */
    private void renovar() {
        Permisos.exigirEscritura(Modulo.MEMBRESIAS);
        Permisos.exigirEscritura(Modulo.PAGOS);
        if (membresiaSel == null) { Ui.error(this, "Seleccione en la pestaña «Membresías» la que desea renovar."); return; }
        Double monto = leerMonto();
        if (monto == null) return;
        Double cambio = validarCobro(monto);
        if (cambio == null) return;
        int f = jTable1.getSelectedRow();
        int clienteId = Integer.parseInt(String.valueOf(jTable1.getValueAt(f, 1)));
        LocalDate finActual = (LocalDate) jTable1.getValueAt(f, 5);
        LocalDate inicio = finActual.isBefore(LocalDate.now()) ? LocalDate.now() : finActual.plusDays(1);
        String plan = plan();
        Membresias m = new Membresias();
        m.setClienteID(clienteId);
        m.setTipoPlan(plan);
        m.setFechaInicio(inicio);
        m.setFechaFinal(inicio.plusDays(Catalogos.PLANES.get(plan)));
        m.setEstado("ACTIVA");
        Pagos p = new Pagos();
        p.setClienteID(clienteId);
        p.setMonto(monto);
        p.setMetodoPago(String.valueOf(jComboBox3.getSelectedItem()));
        p.setFechaPago(LocalDate.now());
        if (trx.procesarPagoYMembresia(p, m)) {
            Ui.info(this, "Renovada: " + plan + " del " + m.getFechaInicio() + " al " + m.getFechaFinal() + "." + resumenCobro(cambio));
            refrescar();
        } else Ui.error(this, "No se pudo renovar la membresía.");
    }

    // ------------------------------------------------------------------ membresías (sin cobro)
    private void editar() {
        Permisos.exigirEscritura(Modulo.MEMBRESIAS);
        if (membresiaSel == null) { Ui.error(this, "Seleccione una membresía de la tabla."); return; }
        int clienteId = clienteElegido();
        if (clienteId < 0) return;
        LocalDate ini = Ui.aLocalDate(jDateChooser1.getDate());
        LocalDate fin = Ui.aLocalDate(jDateChooser2.getDate());
        if (ini == null || fin == null) { Ui.error(this, "Seleccione la fecha de inicio y la fecha final."); return; }
        if (fin.isBefore(ini)) { Ui.error(this, "La fecha final no puede ser anterior a la de inicio."); return; }
        Membresias m = new Membresias();
        m.setId(membresiaSel);
        m.setClienteID(clienteId);
        m.setTipoPlan(plan());
        m.setFechaInicio(ini);
        m.setFechaFinal(fin);
        m.setEstado(String.valueOf(jTable1.getValueAt(jTable1.getSelectedRow(), 6)));
        if (trx.actualizarMembresia(m)) { Ui.info(this, "Membresía actualizada (no genera cobro)."); refrescar(); }
        else Ui.error(this, "No se pudo actualizar la membresía.");
    }

    private void cancelarPlan() {
        Permisos.exigirEscritura(Modulo.MEMBRESIAS);
        if (membresiaSel == null) { Ui.error(this, "Seleccione una membresía de la tabla."); return; }
        if (!Ui.confirmar(this, "¿Cancelar este plan?")) return;
        if (trx.cambiarEstadoMembresiaManual(membresiaSel, "CANCELADA")) { Ui.info(this, "Plan cancelado."); refrescar(); }
        else Ui.error(this, "No se pudo cancelar el plan.");
    }

    private void eliminarMembresia() {
        Permisos.exigirEscritura(Modulo.MEMBRESIAS);
        if (membresiaSel == null) { Ui.error(this, "Seleccione una membresía de la tabla."); return; }
        if (!Ui.confirmar(this, "¿Eliminar esta membresía? (los pagos no se borran)")) return;
        if (trx.eliminarMembresia(membresiaSel)) { Ui.info(this, "Membresía eliminada."); refrescar(); }
        else Ui.error(this, "No se pudo eliminar la membresía.");
    }

    // ------------------------------------------------------------------ historial de pagos
    private void eliminarPago() {
        Permisos.exigirEscritura(Modulo.PAGOS);
        Integer id = Ui.idDeFila(jTable2, 0);
        if (id == null) { Ui.error(this, "Seleccione un pago de la tabla «Historial de pagos»."); return; }
        if (!Ui.confirmar(this, "¿Eliminar este pago? Se descontará de la caja.")) return;
        if (trx.eliminarPago(id)) { Ui.info(this, "Pago eliminado."); filtrar(); }
        else Ui.error(this, "No se pudo eliminar el pago.");
    }

    /** Recibo imprimible del pago seleccionado (menú contextual del historial). */
    private void imprimirRecibo() {
        int f = jTable2.getSelectedRow();
        if (f < 0) { Ui.info(this, "Seleccione un pago de la tabla."); return; }
        new DialogRecibo(javax.swing.SwingUtilities.getWindowAncestor(this), Integer.parseInt(String.valueOf(jTable2.getValueAt(f, 0))),
                String.valueOf(jTable2.getValueAt(f, 2)), Double.parseDouble(String.valueOf(jTable2.getValueAt(f, 4))),
                String.valueOf(jTable2.getValueAt(f, 5)), (LocalDate) jTable2.getValueAt(f, 6)).setVisible(true);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jComboBox1 = new javax.swing.JComboBox<>();
        jComboBox2 = new javax.swing.JComboBox<>();
        jComboBox3 = new javax.swing.JComboBox<>();
        jDateChooser1 = new com.toedter.calendar.JDateChooser();
        jDateChooser2 = new com.toedter.calendar.JDateChooser();
        jTextField1 = new javax.swing.JTextField();
        jTextField2 = new javax.swing.JTextField();
        jTextField3 = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jButton4 = new javax.swing.JButton();
        jButton5 = new javax.swing.JButton();
        jButton6 = new javax.swing.JButton();
        jTabbedPane1 = new javax.swing.JTabbedPane();
        jPanel2 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jPanel3 = new javax.swing.JPanel();
        jLabel12 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        jTextField4 = new javax.swing.JTextField();
        jDateChooser3 = new com.toedter.calendar.JDateChooser();
        jDateChooser4 = new com.toedter.calendar.JDateChooser();
        jButton7 = new javax.swing.JButton();
        jButton8 = new javax.swing.JButton();
        jButton9 = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        jTable2 = new javax.swing.JTable();

        setBackground(new java.awt.Color(26, 32, 44));

        jPanel1.setBackground(new java.awt.Color(38, 46, 61));

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(247, 250, 252));
        jLabel1.setText("MEMBRESÍAS Y PAGOS:");

        jLabel2.setFont(new java.awt.Font("Segoe UI", 0, 12)); // NOI18N
        jLabel2.setForeground(new java.awt.Color(247, 250, 252));
        jLabel2.setText("Venta y renovación de planes, con su historial de pagos.");

        jLabel3.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel3.setForeground(new java.awt.Color(247, 250, 252));
        jLabel3.setText("Cliente:");

        jLabel4.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel4.setForeground(new java.awt.Color(247, 250, 252));
        jLabel4.setText("Plan:");

        jLabel5.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel5.setForeground(new java.awt.Color(247, 250, 252));
        jLabel5.setText("Método de pago:");

        jLabel6.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel6.setForeground(new java.awt.Color(247, 250, 252));
        jLabel6.setText("Inicio:");

        jLabel7.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel7.setForeground(new java.awt.Color(247, 250, 252));
        jLabel7.setText("Fin:");

        jLabel8.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel8.setForeground(new java.awt.Color(247, 250, 252));
        jLabel8.setText("Monto $:");

        jLabel9.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel9.setForeground(new java.awt.Color(247, 250, 252));
        jLabel9.setText("Efectivo recibido $:");

        jLabel10.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel10.setForeground(new java.awt.Color(247, 250, 252));
        jLabel10.setText("Cambio:");

        jLabel11.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel11.setForeground(new java.awt.Color(148, 163, 184));
        jLabel11.setText("—");

        jComboBox1.setForeground(new java.awt.Color(247, 250, 252));
        jComboBox1.setBackground(new java.awt.Color(20, 25, 35));
        jComboBox1.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));

        jComboBox2.setForeground(new java.awt.Color(247, 250, 252));
        jComboBox2.setBackground(new java.awt.Color(20, 25, 35));
        jComboBox2.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jComboBox2.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));
        jComboBox2.addActionListener(this::jComboBox2ActionPerformed);

        jComboBox3.setForeground(new java.awt.Color(247, 250, 252));
        jComboBox3.setBackground(new java.awt.Color(20, 25, 35));
        jComboBox3.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jComboBox3.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Item 1", "Item 2", "Item 3", "Item 4" }));
        jComboBox3.addActionListener(this::jComboBox3ActionPerformed);

        jTextField1.setForeground(new java.awt.Color(247, 250, 252));
        jTextField1.setCaretColor(new java.awt.Color(247, 250, 252));
        jTextField1.setBackground(new java.awt.Color(20, 25, 35));
        jTextField1.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTextField1.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jTextField1.setDisabledTextColor(new java.awt.Color(255, 255, 255));

        jTextField2.setForeground(new java.awt.Color(247, 250, 252));
        jTextField2.setCaretColor(new java.awt.Color(247, 250, 252));
        jTextField2.setBackground(new java.awt.Color(20, 25, 35));
        jTextField2.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTextField2.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jTextField2.setDisabledTextColor(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 260, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jDateChooser1, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jComboBox2, javax.swing.GroupLayout.PREFERRED_SIZE, 220, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jDateChooser2, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jComboBox3, javax.swing.GroupLayout.PREFERRED_SIZE, 180, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, 128, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, 128, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 170, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(10, Short.MAX_VALUE)));
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jComboBox2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jComboBox3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jDateChooser1, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jDateChooser2, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(15, Short.MAX_VALUE)));

        jButton1.setFocusPainted(false);
        jButton1.setBackground(new java.awt.Color(220, 38, 38));
        jButton1.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton1.setForeground(new java.awt.Color(247, 250, 252));
        jButton1.setText("Cobrar");
        jButton1.addActionListener(this::jButton1ActionPerformed);

        jButton2.setFocusPainted(false);
        jButton2.setBackground(new java.awt.Color(46, 56, 75));
        jButton2.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton2.setForeground(new java.awt.Color(247, 250, 252));
        jButton2.setText("Renovar");
        jButton2.addActionListener(this::jButton2ActionPerformed);

        jButton3.setFocusPainted(false);
        jButton3.setBackground(new java.awt.Color(46, 56, 75));
        jButton3.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton3.setForeground(new java.awt.Color(247, 250, 252));
        jButton3.setText("Editar membresía");
        jButton3.addActionListener(this::jButton3ActionPerformed);

        jButton4.setFocusPainted(false);
        jButton4.setBackground(new java.awt.Color(46, 56, 75));
        jButton4.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton4.setForeground(new java.awt.Color(247, 250, 252));
        jButton4.setText("Cancelar plan");
        jButton4.addActionListener(this::jButton4ActionPerformed);

        jButton5.setFocusPainted(false);
        jButton5.setBackground(new java.awt.Color(90, 24, 30));
        jButton5.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton5.setForeground(new java.awt.Color(247, 250, 252));
        jButton5.setText("Eliminar membresía");
        jButton5.addActionListener(this::jButton5ActionPerformed);

        jButton6.setFocusPainted(false);
        jButton6.setBackground(new java.awt.Color(46, 56, 75));
        jButton6.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton6.setForeground(new java.awt.Color(247, 250, 252));
        jButton6.setText("Limpiar");
        jButton6.addActionListener(this::jButton6ActionPerformed);

        jTabbedPane1.setBackground(new java.awt.Color(26, 32, 44));
        jTabbedPane1.setForeground(new java.awt.Color(247, 250, 252));
        jTabbedPane1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N

        jPanel2.setBackground(new java.awt.Color(26, 32, 44));

        jLabel15.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel15.setForeground(new java.awt.Color(247, 250, 252));
        jLabel15.setText("Buscar:");

        jTextField3.setForeground(new java.awt.Color(247, 250, 252));
        jTextField3.setCaretColor(new java.awt.Color(247, 250, 252));
        jTextField3.setBackground(new java.awt.Color(20, 25, 35));
        jTextField3.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTextField3.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jTextField3.setDisabledTextColor(new java.awt.Color(255, 255, 255));

        jTable1.setFillsViewportHeight(true);
        jTable1.setShowGrid(false);
        jTable1.setRowHeight(32);
        jTable1.setSelectionForeground(new java.awt.Color(255, 255, 255));
        jTable1.setSelectionBackground(new java.awt.Color(127, 29, 29));
        jTable1.setBackground(new java.awt.Color(26, 32, 44));
        jTable1.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTable1.setForeground(new java.awt.Color(247, 250, 252));
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4", "Title 5", "Title 6", "Title 7"
            }
        ));
        jTable1.getTableHeader().setBackground(new java.awt.Color(18, 22, 29));
        jTable1.getTableHeader().setForeground(new java.awt.Color(148, 163, 184));
        jTable1.getTableHeader().setFont(new java.awt.Font("Segoe UI", 1, 12));
        jScrollPane1.setViewportView(jTable1);

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addComponent(jLabel15, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, 300, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(6, 6, 6)));
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel15, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(6, 6, 6)));

        jTabbedPane1.addTab("Membresías", jPanel2);

        jPanel3.setBackground(new java.awt.Color(26, 32, 44));

        jLabel12.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel12.setForeground(new java.awt.Color(247, 250, 252));
        jLabel12.setText("Buscar:");

        jLabel13.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel13.setForeground(new java.awt.Color(247, 250, 252));
        jLabel13.setText("Desde:");

        jLabel14.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel14.setForeground(new java.awt.Color(247, 250, 252));
        jLabel14.setText("Hasta:");

        jTextField4.setForeground(new java.awt.Color(247, 250, 252));
        jTextField4.setCaretColor(new java.awt.Color(247, 250, 252));
        jTextField4.setBackground(new java.awt.Color(20, 25, 35));
        jTextField4.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTextField4.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jTextField4.setDisabledTextColor(new java.awt.Color(255, 255, 255));

        jButton7.setFocusPainted(false);
        jButton7.setBackground(new java.awt.Color(46, 56, 75));
        jButton7.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton7.setForeground(new java.awt.Color(247, 250, 252));
        jButton7.setText("Filtrar");
        jButton7.addActionListener(this::jButton7ActionPerformed);

        jButton8.setFocusPainted(false);
        jButton8.setBackground(new java.awt.Color(46, 56, 75));
        jButton8.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton8.setForeground(new java.awt.Color(247, 250, 252));
        jButton8.setText("Todos");
        jButton8.addActionListener(this::jButton8ActionPerformed);

        jButton9.setFocusPainted(false);
        jButton9.setBackground(new java.awt.Color(90, 24, 30));
        jButton9.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        jButton9.setForeground(new java.awt.Color(247, 250, 252));
        jButton9.setText("Eliminar pago");
        jButton9.addActionListener(this::jButton9ActionPerformed);

        jTable2.setFillsViewportHeight(true);
        jTable2.setShowGrid(false);
        jTable2.setRowHeight(32);
        jTable2.setSelectionForeground(new java.awt.Color(255, 255, 255));
        jTable2.setSelectionBackground(new java.awt.Color(127, 29, 29));
        jTable2.setBackground(new java.awt.Color(26, 32, 44));
        jTable2.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        jTable2.setForeground(new java.awt.Color(247, 250, 252));
        jTable2.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null},
                {null, null, null, null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4", "Title 5", "Title 6", "Title 7"
            }
        ));
        jTable2.getTableHeader().setBackground(new java.awt.Color(18, 22, 29));
        jTable2.getTableHeader().setForeground(new java.awt.Color(148, 163, 184));
        jTable2.getTableHeader().setFont(new java.awt.Font("Segoe UI", 1, 12));
        jScrollPane2.setViewportView(jTable2);

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jTextField4, javax.swing.GroupLayout.PREFERRED_SIZE, 260, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(24, 24, 24)
                        .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jDateChooser3, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(24, 24, 24)
                        .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jDateChooser4, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(24, 24, 24)
                        .addComponent(jButton7, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(12, 12, 12)
                        .addComponent(jButton8, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jButton9, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(6, 6, 6)));
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel12, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jTextField4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel13, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jDateChooser3, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jDateChooser4, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8, 8, 8)));

        jTabbedPane1.addTab("Historial de pagos", jPanel3);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap(20, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jButton4, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jTabbedPane1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(20, Short.MAX_VALUE)));
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(22, 22, 22)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jButton6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jTabbedPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 470, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(22, Short.MAX_VALUE)));
    }// </editor-fold>//GEN-END:initComponents

    private void jComboBox2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jComboBox2ActionPerformed
        aplicarConcepto();
    }//GEN-LAST:event_jComboBox2ActionPerformed

    private void jComboBox3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jComboBox3ActionPerformed
        actualizarModo();
    }//GEN-LAST:event_jComboBox3ActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        cobrar();
    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        renovar();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        editar();
    }//GEN-LAST:event_jButton3ActionPerformed

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton4ActionPerformed
        cancelarPlan();
    }//GEN-LAST:event_jButton4ActionPerformed

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton5ActionPerformed
        eliminarMembresia();
    }//GEN-LAST:event_jButton5ActionPerformed

    private void jButton6ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton6ActionPerformed
        limpiar();
    }//GEN-LAST:event_jButton6ActionPerformed

    private void jButton7ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton7ActionPerformed
        filtrar();
    }//GEN-LAST:event_jButton7ActionPerformed

    private void jButton8ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton8ActionPerformed
        todos();
    }//GEN-LAST:event_jButton8ActionPerformed

    private void jButton9ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton9ActionPerformed
        eliminarPago();
    }//GEN-LAST:event_jButton9ActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JButton jButton6;
    private javax.swing.JButton jButton7;
    private javax.swing.JButton jButton8;
    private javax.swing.JButton jButton9;
    private javax.swing.JComboBox<String> jComboBox1;
    private javax.swing.JComboBox<String> jComboBox2;
    private javax.swing.JComboBox<String> jComboBox3;
    private com.toedter.calendar.JDateChooser jDateChooser1;
    private com.toedter.calendar.JDateChooser jDateChooser2;
    private com.toedter.calendar.JDateChooser jDateChooser3;
    private com.toedter.calendar.JDateChooser jDateChooser4;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JTabbedPane jTabbedPane1;
    private javax.swing.JTable jTable1;
    private javax.swing.JTable jTable2;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField4;
    // End of variables declaration//GEN-END:variables
}
