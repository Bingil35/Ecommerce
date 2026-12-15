import { BrowserRouter, HashRouter } from 'react-router-dom';
import { isPagesBuild, isPagesPreview } from '../services/api/deployment';

import PublicRoutes from './PublicRoutes';
import CustomerRoutes from './CustomerRoutes';
import SellerRoutes from './SellerRoutes';
import ShopOwnerRoutes from './ShopOwnerRoutes';
import AdminRoutes from './AdminRoutes';

const AppRoutes = () => {
  const Router = isPagesBuild ? HashRouter : BrowserRouter;

  return (
    <Router>
      {isPagesPreview && (
        <aside className="bg-amber-100 px-4 py-2 text-center text-sm text-amber-950">
          Bản xem trước giao diện — chưa kết nối máy chủ. Đăng nhập, dữ liệu sản phẩm và đặt hàng chưa khả dụng.
        </aside>
      )}
      <PublicRoutes />
      <CustomerRoutes />
      <SellerRoutes />
      <ShopOwnerRoutes />
      <AdminRoutes />
    </Router>
  );
};

export default AppRoutes;
