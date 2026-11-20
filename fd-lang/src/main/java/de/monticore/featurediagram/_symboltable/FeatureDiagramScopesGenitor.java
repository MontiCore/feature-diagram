/* (c) https://github.com/MontiCore/monticore */
package de.monticore.featurediagram._symboltable;

import de.monticore.expressions.commonexpressions._ast.ASTQualifiedNameExpression;
import de.monticore.expressions.commonexpressions._visitor.CommonExpressionsVisitor2;
import de.monticore.expressions.expressionsbasis._ast.ASTNameExpression;
import de.monticore.featurediagram.FeatureDiagramMill;
import de.monticore.featurediagram._ast.ASTFDCompilationUnit;
import de.monticore.featurediagram._ast.ASTFeatureDiagram;
import de.monticore.featurediagram._ast.ASTFeatureTreeRule;
import de.monticore.featurediagram._ast.ASTGroupPart;
import de.monticore.featurediagram._visitor.FeatureDiagramTraverser;
import de.monticore.types3.util.PostTypeCheckNodeReplacer;

import java.util.Deque;

import static de.monticore.featurediagram._symboltable.FeatureModelImporter.importFD;

/**
 * This class builds up the symbols and scopes from an AST of an FD model.
 */
public class FeatureDiagramScopesGenitor extends FeatureDiagramScopesGenitorTOP {

  /**
   * Create the symbl table for a passed AST of an FD model.
   *
   * @param rootNode
   * @return
   */
  @Override
  public IFeatureDiagramArtifactScope createFromAST(ASTFDCompilationUnit rootNode) {
    String packageName = rootNode.isPresentPackage() ? rootNode.getPackage().toString() : "";
    handleImportStatements(rootNode);
    replaceFeatureNames(rootNode);
    IFeatureDiagramArtifactScope artifactScope = super.createFromAST(rootNode);
    artifactScope.setPackageName(packageName);
    return artifactScope;
  }

  /**
   * Names in cross-tree constraints are names of features (flat namespace),
   * thus, they are represented as NameExpressions instead of qualified names.
   *
   * @param rootNode
   */
  protected void replaceFeatureNames(ASTFDCompilationUnit rootNode) {
    FeatureDiagramTraverser traverser = FeatureDiagramMill.inheritanceTraverser();
    traverser.add4CommonExpressions(new CommonExpressionsVisitor2() {
      @Override
      public void visit(ASTQualifiedNameExpression node) {
        if (node.getMCQualifiedName().sizeParts() == 1) {
          ASTNameExpression feature = FeatureDiagramMill.nameExpressionBuilder()
              .setName(node.getMCQualifiedName().getParts(0))
              .set_SourcePositionStart(node.get_SourcePositionStart())
              .set_SourcePositionEnd(node.get_SourcePositionEnd())
              .build();
          PostTypeCheckNodeReplacer.addReplacement(node, feature);
        }
      }
    });
    rootNode.accept(traverser);
    PostTypeCheckNodeReplacer.replace(FeatureDiagramMill::inheritanceTraverser, rootNode);
  }

  /**
   * This method adds features on the right-hand side of feature tree rules to the symbl table
   *
   * @param node
   */
  @Override
  public void visit(ASTGroupPart node) {
    super.visit(node);
    createFeatureSymbolOnFirstOccurrence(node.getName());
  }

  /**
   * This method adds features on the left-hand side of feature tree rules to the symbl table
   *
   * @param node
   */
  @Override
  public void visit(ASTFeatureTreeRule node) {
    super.visit(node);
    createFeatureSymbolOnFirstOccurrence(node.getName());
  }

  /**
   * This method iterates over imported feature diagrams through import statements and
   * for each of these, adds all elements of the imported feature diagram to the AST of the
   * current feature diagram.
   *
   * @param ast
   */
  protected void handleImportStatements(ASTFDCompilationUnit ast) {
    ASTFeatureDiagram currentFD = ast.getFeatureDiagram();
    ASTFeatureDiagram importedFD = importFD(ast.getMCImportStatementList(), currentFD.getName());
    // add all features and cross-tree constraints of imported FD to the current FD
    if(null != importedFD){
      currentFD.addAllFDElements(importedFD.getFDElementList());
    }
  }

  /**
   * creates a FeatureSymbol on the first occurrence of a feature name in the current model
   * and adds this symbol to the Feature Diagram's scope
   *
   * @param name
   */
  protected void createFeatureSymbolOnFirstOccurrence(String name) {
    // if this feature name has already occured in the current feature model, stop
    if (!getCurrentScope().get().resolveFeatureLocally(name).isPresent()) {
      //otherwise, create new FeatureSymbol
      getCurrentScope().get().add(FeatureDiagramMill
          .featureSymbolBuilder()
          .setName(name)
          .build());
    }
  }

}
