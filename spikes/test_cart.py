"""MINI-S002：購物規則試作，非 Kotlin／Compose 驗收。"""
import unittest

def total(catalog, quantities):
    amount = 0
    for sku, quantity in quantities.items():
        if sku not in catalog or type(quantity) is not int or quantity <= 0:
            raise ValueError("商品或數量無效")
        price, available = catalog[sku]
        if quantity > available:
            raise ValueError("庫存不足")
        amount += price * quantity
    return amount

class CartTests(unittest.TestCase):
    def test_price_is_recalculated_from_catalog(self):
        self.assertEqual(total({"item": (120, 5)}, {"item": 2}), 240)

    def test_invalid_quantity_and_stock_are_rejected(self):
        for quantity in [-1, 0, 6, True]:
            with self.assertRaises(ValueError):
                total({"item": (120, 5)}, {"item": quantity})

if __name__ == "__main__":
    unittest.main()
