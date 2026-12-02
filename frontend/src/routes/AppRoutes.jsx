import { Routes, Route } from 'react-router-dom'
import MainLayout from '../layouts/MainLayout'
import Dashboard from '../pages/Dashboard'
import NotFound from '../pages/NotFound'
import Login from '../pages/Login'
import PendingPage from '../pages/PendingPage'
import ProtectedRoute from '../auth/ProtectedRoute'
import Citas from '../pages/recepcion/Citas'
import Agenda from '../pages/medico/Agenda'
import Pacientes from '../pages/recepcion/Pacientes'
import Medicos from '../pages/admin/Medicos'
import Historial from '../pages/medico/Historial'
import NuevaConsulta from '../pages/medico/NuevaConsulta'

function AppRoutes() {
  return (
    <Routes>
      {/* Ruta pública */}
      <Route path="/login" element={<Login />} />

      {/* Todas las rutas internas requieren sesión */}
      <Route element={<ProtectedRoute />}>
        <Route element={<MainLayout />}>
          <Route index element={<Dashboard />} />

          {/* Pacientes: los tres roles */}
          <Route element={
            <ProtectedRoute
              rolesPermitidos={['ADMIN', 'RECEPCIONISTA', 'MEDICO']}
            />
          }>
            <Route
              path="pacientes"
              element={<Pacientes />}
            />
            <Route path="citas" element={<Citas />} />
          </Route>

          {/* Médicos: administración y recepción */}
          <Route element={
            <ProtectedRoute
              rolesPermitidos={['ADMIN', 'RECEPCIONISTA']}
            />
          }>
            <Route
              path="medicos"
              element={<Medicos />}
            />
          </Route>

          {/* Módulos del médico */}
          <Route element={
            <ProtectedRoute rolesPermitidos={['MEDICO']} />
          }>
            <Route path="agenda" element={<Agenda />} />
             <Route
               path="historial" 
               element={<Historial />} 
            />
              <Route 
               path="consultas" 
               element={<NuevaConsulta />} 
              />
          </Route>

          {/* Administración de usuarios */}
          <Route element={
            <ProtectedRoute rolesPermitidos={['ADMIN']} />
          }>
            <Route
              path="usuarios"
              element={<PendingPage title="Gestión de usuarios" />}
            />
          </Route>

          <Route path="*" element={<NotFound />} />
        </Route>
      </Route>
    </Routes>
  )
}

export default AppRoutes