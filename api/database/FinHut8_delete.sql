-- ATENÇÃO! Exclui a estrutura e todos os dados do Hut8.
-- Confira o banco selecionado e faça backup antes de executar.
-- Preserva o schema public, a extensão pgcrypto e objetos externos.
-- Sem CASCADE, uma dependência externa cancela a operação.
BEGIN;
DROP VIEW IF EXISTS public.vw_consumo_orcamento, public.vw_consumo_subverba,
    public.vw_saldo_caixa;

DROP TABLE IF EXISTS
    public.comprovante, public.transacao, public.prestacao, public.contrato,
    public.projeto, public.solicitacao_orcamento, public.subverba,
    public.distribuicao_orcamento, public.orcamento_periodo, public.meta_financeira,
    public.categoria_orcamentaria, public.caixa, public.funcionario,
    public.usuario, public.squad, public.empresa_junior;

DROP FUNCTION IF EXISTS public.validar_reserva_subverba(),
    public.validar_percentual_subverbas(), public.validar_total_subverbas(),
    public.vincular_funcionario_ao_usuario();
COMMIT;
