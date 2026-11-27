const formatarCentavos = (centavos: number) => (centavos / 100).toLocaleString('pt-BR', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
});

export function aplicarMascaraMoeda(valor: string, limiteDigitos = 10) {
    const digitos = valor.replace(/\D/g, '').slice(0, limiteDigitos);
    return digitos ? formatarCentavos(Number(digitos)) : '';
}

export function converterMoeda(valor: string) {
    return Number(valor.replace(/\./g, '').replace(',', '.'));
}
