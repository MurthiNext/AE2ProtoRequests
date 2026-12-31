package com.murthinext.ae2pr.api.material;

/**
 * 常用元素常量：原子序数与中子数对齐 GregTech Modern，便于外部材料数据直接映射。
 */
public final class Elements {

    public static final Element H = new Element("H", "Hydrogen", 1, 0);
    public static final Element C = new Element("C", "Carbon", 6, 6);
    public static final Element N = new Element("N", "Nitrogen", 7, 7);
    public static final Element O = new Element("O", "Oxygen", 8, 8);
    public static final Element Al = new Element("Al", "Aluminium", 13, 13);
    public static final Element Si = new Element("Si", "Silicon", 14, 14);
    public static final Element S = new Element("S", "Sulfur", 16, 16);
    public static final Element Ca = new Element("Ca", "Calcium", 20, 20);
    public static final Element Fe = new Element("Fe", "Iron", 26, 30);
    public static final Element Cu = new Element("Cu", "Copper", 29, 34);
    public static final Element Sr = new Element("Sr", "Strontium", 38, 49);
    public static final Element Zr = new Element("Zr", "Zirconium", 40, 51);
    public static final Element Ba = new Element("Ba", "Barium", 56, 81);
    public static final Element Au = new Element("Au", "Gold", 79, 117);
    public static final Element CRYSTALINE = Element.unknown("Cy♢", "Crystaline");
    public static final Element SCULK = Element.unknown("Sk", "Sculk");
    public static final Element ECHO = Element.unknown("Ec", "Echo");
    public static final Element MATTER = Element.unknown("Mx", "Matter");

    private Elements() {}
}
