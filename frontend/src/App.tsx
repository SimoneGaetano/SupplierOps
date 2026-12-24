import { QueryClientProvider } from '@tanstack/react-query';
import { useEffect } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';

import { AuthProvider } from './auth/AuthProvider';
import { RequireAuth } from './auth/RequireAuth';
import { AppShell } from './components/layout/AppShell';
import { hideSplash } from './lib/splash';
import { HomePage } from './pages/HomePage';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { OfferDetailPage } from './pages/offers/OfferDetailPage';
import { OfferEditPage } from './pages/offers/OfferEditPage';
import { OfferNewPage } from './pages/offers/OfferNewPage';
import { OrderDetailPage } from './pages/orders/OrderDetailPage';
import { OrdersPage } from './pages/orders/OrdersPage';
import { ProductDetailPage } from './pages/ProductDetailPage';
import { ProductsPage } from './pages/ProductsPage';
import { ReportDetailPage } from './pages/ReportDetailPage';
import { ReportsPage } from './pages/ReportsPage';
import { RfqComparePage } from './pages/rfqs/RfqComparePage';
import { RfqDetailPage } from './pages/rfqs/RfqDetailPage';
import { RfqEditPage } from './pages/rfqs/RfqEditPage';
import { RfqNewPage } from './pages/rfqs/RfqNewPage';
import { RfqsPage } from './pages/rfqs/RfqsPage';
import { SearchPage } from './pages/SearchPage';
import { SupplierDetailPage } from './pages/SupplierDetailPage';
import { SuppliersPage } from './pages/SuppliersPage';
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
                <Route path="suppliers/:supplierId" element={<SupplierDetailPage />} />
                <Route path="products" element={<ProductsPage />} />
                <Route path="products/:productId" element={<ProductDetailPage />} />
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
                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Routes>
          </BrowserRouter>
        </AuthProvider>
      </QueryClientProvider>
    </ThemeProvider>
  );
}
