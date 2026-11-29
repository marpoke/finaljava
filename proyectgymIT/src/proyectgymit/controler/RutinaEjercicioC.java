/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package proyectgymit.controler;
import proyectgymit.config.conexionbd;
import proyectgymit.model.RutinaEjercicio;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import proyectgymit.security.Permisos;
import proyectgymit.security.Permisos.Modulo;
/**
 *
 * @author mario
 */
public class RutinaEjercicioC {
    public boolean agregarEjercicioARutina(RutinaEjercicio detalle) {
        Permisos.exigirEscritura(Modulo.RUTINAS);
        String sql = "INSERT INTO rutina_ejercicio (rutina_id, ejercicio_id, series, repeticiones) VALUES (?, ?, ?, ?)";
        try (Connection BD = conexionbd.getConexion(); PreparedStatement ps = BD.prepareStatement(sql)) {
            ps.setInt(1, detalle.getRutinaID());
            ps.setInt(2, detalle.getEjercicioID());
            ps.setInt(3, detalle.getSeries());
            ps.setInt(4, detalle.getRepeticiones());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) { return false; }
    }

    public boolean quitarEjercicioDeRutina(int id) {
        Permisos.exigirEscritura(Modulo.RUTINAS);
        try (Connection BD = conexionbd.getConexion(); PreparedStatement ps = BD.prepareStatement("DELETE FROM rutina_ejercicio WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) { System.err.println("Error: " + e.getMessage()); return false; }
    }

    /** Filas: id, ejercicio, series, repeticiones. */
    public List<Object[]> listarDetalle(int rutinaId) {
        List<Object[]> filas = new ArrayList<>();
        String sql = "SELECT re.id, e.nombre, re.series, re.repeticiones FROM rutina_ejercicio re "
                + "INNER JOIN ejercicios e ON re.ejercicio_id = e.id WHERE re.rutina_id = ? ORDER BY re.id";
        try (Connection BD = conexionbd.getConexion(); PreparedStatement ps = BD.prepareStatement(sql)) {
            ps.setInt(1, rutinaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) filas.add(new Object[]{rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4)});
            }
        } catch (SQLException e) { System.err.println("Error: " + e.getMessage()); }
        return filas;
    }
}
