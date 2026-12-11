package com.murthinext.ae2pr.device.quantum_interface;

import appeng.items.parts.PartItem;

public class QuantumEntanglementInterfacePartItem extends PartItem<QuantumEntanglementInterfacePart> {

    public QuantumEntanglementInterfacePartItem(Properties properties) {
        super(properties, QuantumEntanglementInterfacePart.class, QuantumEntanglementInterfacePart::new);
    }
}
