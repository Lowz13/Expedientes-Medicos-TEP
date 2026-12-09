import { Routes, Route } from 'react-router-dom'
import MainLayout from '../layouts/MainLayout'
import Dashboard from '../pages/Dashboard'
import NotFound from '../pages/NotFound'
import AccesoDenegado from '../pages/AccesoDenegado'
import Login from '../pages/Login'
import Usuarios from '../pages/admin/Usuarios'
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
      <Route path="/login" element={<Login />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<MainLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="acceso-denegado" element={<AccesoDenegado />} />

          <Route element={<ProtectedRoute rolesPermitidos={['ADMIN', 'RECEPCIONISTA', 'MEDICO']} />}>
            <Route path="pacientes" element={<Pacientes />} />
            <Route path="citas" element={<Citas />} />
          </Route>

          <Route element={<ProtectedRoute rolesPermitidos={['ADMIN', 'RECEPCIONISTA']} />}>
            <Route path="medicos" element={<Medicos />} />
          </Route>

          <Route element={<ProtectedRoute rolesPermitidos={['ADMIN', 'MEDICO']} />}>
            <Route path="historial" element={<Historial />} />
          </Route>

          <Route element={<ProtectedRoute rolesPermitidos={['MEDICO']} />}>
            <Route path="agenda" element={<Agenda />} />
            <Route path="consultas" element={<NuevaConsulta />} />
          </Route>

          <Route element={<ProtectedRoute rolesPermitidos={['ADMIN']} />}>
            <Route path="usuarios" element={<Usuarios />} />
          </Route>

          <Route path="*" element={<NotFound />} />
        </Route>
      </Route>
    </Routes>
  )
}

export default AppRoutes