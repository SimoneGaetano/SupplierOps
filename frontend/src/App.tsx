import { QueryClientProvider } from '@tanstack/react-query';
import { useEffect } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';

import { AuthProvider } from './auth/AuthProvider';
import { RequireAuth } from './auth/RequireAuth';
import { AppShell } from './components/layout/AppShell';
import { IntakeOperationProvider } from './intake/IntakeOperationProvider';
import { hideSplash } from './lib/splash';
import { DeliveryDetailPage } from './pages/deliveries/DeliveryDetailPage';
import { DeliveryNewPage } from './pages/deliveries/DeliveryNewPage';
import { HomePage } from './pages/HomePage';
import { IncidentDetailPage } from './pages/incidents/IncidentDetailPage';
import { IncidentsPage } from './pages/incidents/IncidentsPage';
import { IntakePage } from './pages/IntakePage';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { OfferDetailPage } from './pages/offers/OfferDetailPage';
import { OfferEditPage } from './pages/offers/OfferEditPage';
import { OfferNewPage } from './pages/offers/OfferNewPage';
import { OrderDetailPage } from './pages/orders/OrderDetailPage';
import { OrdersPage } from './pages/orders/OrdersPage';
import { ProductDetailPage } from './pages/ProductDetailPage';
import { ProductEditPage } from './pages/products/ProductEditPage';
import { ProductNewPage } from './pages/products/ProductNewPage';
import { ProductsPage } from './pages/ProductsPage';
import { ReportDetailPage } from './pages/ReportDetailPage';
import { ReportsPage } from './pages/ReportsPage';
import { RfqComparePage } from './pages/rfqs/RfqComparePage';
import { RfqDetailPage } from './pages/rfqs/RfqDetailPage';
import { RfqEditPage } from './pages/rfqs/RfqEditPage';
import { RfqNewPage } from './pages/rfqs/RfqNewPage';
import { RfqsPage } from './pages/rfqs/RfqsPage';
import { SearchPage } from './pages/SearchPage';
import { SettingsPage } from './pages/settings/SettingsPage';
import { SupplierDetailPage } from './pages/SupplierDetailPage';
import { SuppliersPage } from './pages/SuppliersPage';
import { SupplierContactEditPage } from './pages/suppliers/SupplierContactEditPage';
import { SupplierContactNewPage } from './pages/suppliers/SupplierContactNewPage';
import { SupplierEditPage } from './pages/suppliers/SupplierEditPage';
import { SupplierNewPage } from './pages/suppliers/SupplierNewPage';
import { UserNewPage } from './pages/users/UserNewPage';
import { UsersPage } from './pages/users/UsersPage';
import { queryClient } from './queryClient';
import { ThemeProvider } from './theme/ThemeProvider';

/**
 * Rotte della SPA: `/login` è pubblica, tutte le altre stanno dentro la struttura (shell) e
 * passano dalla guardia di sessione. Una rotta sconosciuta mostra «non trovata» dentro la shell.
 *
 * Il `ThemeProvider` sta all'esterno di tutto: il tema serve anche alla pagina di login, che è
 * fuori dalla shell.
 */
export function App() {
  useEffect(() => {
    // React ha montato: la splash scritta a mano in index.html può sparire (mai prima di ~500 ms).
    hideSplash();
  }, []);

  return (
    <ThemeProvider>
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <IntakeOperationProvider>
            <BrowserRouter>
              <Routes>
                <Route path="/login" element={<LoginPage />} />
                <Route
                  element={
                    <RequireAuth>
                      <AppShell />
                    </RequireAuth>
                  }
                >
                  <Route index element={<HomePage />} />
                  <Route path="search" element={<SearchPage />} />
                  <Route path="suppliers" element={<SuppliersPage />} />
                  <Route path="suppliers/new" element={<SupplierNewPage />} />
                  <Route path="suppliers/:supplierId" element={<SupplierDetailPage />} />
                  <Route path="suppliers/:supplierId/edit" element={<SupplierEditPage />} />
                  <Route
                    path="suppliers/:supplierId/contacts/new"
                    element={<SupplierContactNewPage />}
                  />
                  <Route
                    path="suppliers/:supplierId/contacts/:contactId/edit"
                    element={<SupplierContactEditPage />}
                  />
                  <Route path="products" element={<ProductsPage />} />
                  <Route path="products/new" element={<ProductNewPage />} />
                  <Route path="products/:productId" element={<ProductDetailPage />} />
                  <Route path="products/:productId/edit" element={<ProductEditPage />} />
                  <Route path="reports" element={<ReportsPage />} />
                  <Route path="reports/:supplierId" element={<ReportDetailPage />} />
                  <Route path="rfqs" element={<RfqsPage />} />
                  <Route path="rfqs/new" element={<RfqNewPage />} />
                  <Route path="rfqs/:rfqId" element={<RfqDetailPage />} />
                  <Route path="rfqs/:rfqId/edit" element={<RfqEditPage />} />
                  <Route path="rfqs/:rfqId/compare" element={<RfqComparePage />} />
                  <Route path="rfqs/:rfqId/offers/new" element={<OfferNewPage />} />
                  <Route path="offers/:offerId" element={<OfferDetailPage />} />
                  <Route path="offers/:offerId/edit" element={<OfferEditPage />} />
                  <Route path="orders" element={<OrdersPage />} />
                  <Route path="orders/:orderId" element={<OrderDetailPage />} />
                  <Route path="orders/:orderId/deliveries/new" element={<DeliveryNewPage />} />
                  <Route path="deliveries/:deliveryId" element={<DeliveryDetailPage />} />
                  <Route path="incidents" element={<IncidentsPage />} />
                  <Route path="incidents/:incidentId" element={<IncidentDetailPage />} />
                  <Route path="users" element={<UsersPage />} />
                  <Route path="users/new" element={<UserNewPage />} />
                  <Route path="settings" element={<SettingsPage />} />
                  <Route path="intake" element={<IntakePage />} />
                  <Route path="*" element={<NotFoundPage />} />
                </Route>
              </Routes>
            </BrowserRouter>
          </IntakeOperationProvider>
        </AuthProvider>
      </QueryClientProvider>
    </ThemeProvider>
  );
}
