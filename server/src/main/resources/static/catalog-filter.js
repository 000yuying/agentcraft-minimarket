// 商品列表的篩選與排序；只用 API 實際回傳的欄位，條件寫在網址，重新整理或分享後仍相同。
export const PRICES = [
 {key:'', label:'不限'},
 {key:'0-200', label:'$200 以下', min:0, max:200},
 {key:'200-500', label:'$200–$500', min:200, max:500},
 {key:'500-', label:'$500 以上', min:500, max:Infinity},
];
export const SORTS = [
 {key:'', label:'店長排列'},
 {key:'price_asc', label:'價格低到高'},
 {key:'price_desc', label:'價格高到低'},
];
const known = (list, key) => list.some(item => item.key === key) ? key : '';
export const noFilters = () => ({price:'', stock:false, sort:''});

/** 看不懂的值一律忽略，不讓舊網址變成空白列表。 */
export function readFilters(search) {
 const params = new URLSearchParams(search);
 return {
  category: params.get('category') || '全部',
  q: (params.get('q') || '').slice(0, 80),
  filters: {price: known(PRICES, params.get('price')), stock: params.get('stock') === '1', sort: known(SORTS, params.get('sort'))},
 };
}
/** 保留與篩選無關的參數。 */
export function writeFilters(search, {category, q, filters}) {
 const params = new URLSearchParams(search);
 const values = {category: category === '全部' ? '' : category, q: q.trim(), price: filters.price, stock: filters.stock ? '1' : '', sort: filters.sort};
 for (const [key, value] of Object.entries(values)) value ? params.set(key, value) : params.delete(key);
 const text = params.toString();
 return text && `?${text}`;
}
export function filterProducts(products, {category, q, filters}) {
 const text = q.trim().toLocaleLowerCase(), price = PRICES.find(item => item.key === filters.price);
 const shown = products.filter(p => (category === '全部' || p.category === category)
  && p.name.toLocaleLowerCase().includes(text)
  && (!price?.key || (p.unitPrice >= price.min && p.unitPrice <= price.max))
  && (!filters.stock || p.stock > 0));
 const direction = {price_asc: 1, price_desc: -1}[filters.sort];
 return direction ? shown.sort((a, b) => direction * (a.unitPrice - b.unitPrice)) : shown;
}
/** 已套用的條件；排序不算條件。 */
export function activeFilters({q, filters}) {
 return [
  ...(q.trim() ? [{key:'q', label:`搜尋：${q.trim()}`}] : []),
  ...(filters.price ? [{key:'price', label:PRICES.find(item => item.key === filters.price).label}] : []),
  ...(filters.stock ? [{key:'stock', label:'只看有現貨'}] : []),
 ];
}
