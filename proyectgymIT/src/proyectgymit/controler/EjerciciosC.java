/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package proyectgymit.controler;
import proyectgymit.config.conexionbd;
import proyectgymit.model.Ejercicios;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import proyectgymit.util.Item;
import proyectgymit.security.Permisos;
import proyectgymit.security.Permisos.Modulo;
/**
 *
 * @author mario
 */
public class EjerciciosC {
    
    public boolean registrarEjercicios (Ejercicios ejercicio){
        Permisos.exigirEscritura(Modulo.EJERCICIOS);
        String sql = "INSERT INTO ejercicios (nombre, grupo_muscular, descripcion) VALUES (?,?,?)";
        try (Connection BD = conexionbd.getConexion();
             PreparedStatement ps = BD.prepareStatement(sql)){
            ps.setString(1, ejercicio.getNombre());
            ps.setString(2, ejercicio.getGrupoMuscular());
            ps.setString(3, ejercicio.getDescripcion());
            return ps.executeUpdate() > 0 ;
           
        } catch (SQLException e){
            System.err.println("error: " + e.getMessage());
        }
        return false;
    }
    
    public boolean actualizarEjercicios(Ejercicios ejercicio){
        Permisos.exigirEscritura(Modulo.EJERCICIOS);
        String sql = "UPDATE ejercicios SET nombre = ?, grupo_muscular = ?, descripcion = ? WHERE id = ?";
        try (Connection BD = conexionbd.getConexion();
             PreparedStatement ps = BD.prepareStatement(sql)){
            ps.setString(1, ejercicio.getNombre());
            ps.setString(2, ejercicio.getGrupoMuscular());
            ps.setString(3, ejercicio.getDescripcion());
            ps.setInt(4, ejercicio.getId());
            return ps.executeUpdate() > 0;
        }catch (SQLException e){
            System.err.println("error: " + e.getMessage());
        
        }
        return false;
    }
    
    public boolean eliminarEjercicios(Ejercicios ejercicio){
        Permisos.exigirEscritura(Modulo.EJERCICIOS);
        String sql = "DELETE FROM ejercicios WHERE id = ?";
        try(Connection BD = conexionbd.getConexion();
            PreparedStatement ps = BD.prepareStatement(sql)){
            ps.setInt(1, ejercicio.getId());
            return ps.executeUpdate() > 0 ;
            
        }catch (SQLException e){
            System.err.println("error: "+ e.getMessage()); 
        }
        return false;
    }
    
    public List<Ejercicios> listarEjercicios(){
        List<Ejercicios> lista = new ArrayList<>();
        String sql = "SELECT id, nombre, grupo_muscular, descripcion FROM ejercicios";
        try(Connection BD = conexionbd.getConexion();
            PreparedStatement ps = BD.prepareStatement(sql);
            ResultSet rs = ps.executeQuery()){
            while (rs.next()){
                     lista.add(new Ejercicios(
                        rs.getInt("id"),
                        rs.getString("nombre"),
                        rs.getString("grupo_muscular"),
                        rs.getString("descripcion")
                ));
            }
        }catch(SQLException e){
            System.err.println("error: " + e.getMessage());
        }
            
        return lista;
    }

    public List<Item> listarEjerciciosCombo() {
        List<Item> lista = new ArrayList<>();
        for (Ejercicios e : listarEjercicios()) lista.add(new Item(e.getId(), e.getNombre()));
        return lista;
    }

    
}
