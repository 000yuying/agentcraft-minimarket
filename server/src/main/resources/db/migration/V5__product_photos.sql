-- MINI-S006：商品圖由扁平 SVG 插圖改為實拍照片；illustration 欄位改存完整靜態路徑。
UPDATE products SET illustration = '/products/' || illustration || '.webp'
WHERE illustration ~ '^[a-z0-9-]+$';
